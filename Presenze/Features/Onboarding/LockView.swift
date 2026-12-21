import SwiftUI

struct LockView: View {
    @EnvironmentObject private var app: AppState
    @State private var pin = ""
    @State private var errorText = ""
    @State private var didTryBiometric = false

    private let columns = Array(repeating: GridItem(.flexible(), spacing: 16), count: 3)

    var body: some View {
        ZStack {
            LinearGradient(
                colors: [AppTheme.brandDark, AppTheme.brand],
                startPoint: .topLeading,
                endPoint: .bottomTrailing
            )
            .ignoresSafeArea()

            VStack(spacing: 18) {
                Spacer(minLength: 20)
                ZStack {
                    Circle()
                        .fill(Color.white.opacity(0.14))
                        .frame(width: 84, height: 84)
                    Image(systemName: "lock.shield.fill")
                        .font(.system(size: 36, weight: .semibold))
                        .foregroundStyle(.white)
                }
                Text(app.displayBusinessName)
                    .font(.title3.weight(.bold))
                    .foregroundStyle(.white)
                Text("Inserisci il PIN per sbloccare")
                    .font(.subheadline)
                    .foregroundStyle(.white.opacity(0.8))

                HStack(spacing: 16) {
                    ForEach(0..<4, id: \.self) { index in
                        Circle()
                            .fill(index < pin.count ? Color.white : Color.white.opacity(0.25))
                            .frame(width: 14, height: 14)
                    }
                }
                .padding(.top, 4)

                Text(errorText.isEmpty ? " " : errorText)
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(Color.yellow)

                LazyVGrid(columns: columns, spacing: 16) {
                    ForEach(1...9, id: \.self) { number in
                        keyButton(String(number))
                    }
                    Color.clear.frame(width: 68, height: 68)
                    keyButton("0")
                    Button {
                        if !pin.isEmpty { pin.removeLast() }
                        errorText = ""
                    } label: {
                        Image(systemName: "delete.left")
                            .font(.title3.weight(.semibold))
                            .foregroundStyle(.white)
                            .frame(width: 68, height: 68)
                            .background(Color.white.opacity(0.10))
                            .clipShape(Circle())
                    }
                    .buttonStyle(.plain)
                }
                .padding(.top, 4)

                if app.biometricEnabled && BiometricAuth.isAvailable {
                    Button {
                        Task { await tryBiometric(force: true) }
                    } label: {
                        Label("Sblocca con \(BiometricAuth.biometryName)", systemImage: "faceid")
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(.white)
                            .padding(.horizontal, 18)
                            .padding(.vertical, 10)
                            .background(Color.white.opacity(0.14))
                            .clipShape(Capsule())
                    }
                    .buttonStyle(.plain)
                }
                Spacer(minLength: 20)
            }
            .padding(.horizontal, 24)
        }
        .task {
            await tryBiometric(force: false)
        }
    }

    private func keyButton(_ digit: String) -> some View {
        Button {
            append(digit)
        } label: {
            Text(digit)
                .font(.system(size: 26, weight: .semibold, design: .rounded))
                .foregroundStyle(.white)
                .frame(width: 68, height: 68)
                .background(Color.white.opacity(0.14))
                .clipShape(Circle())
        }
        .buttonStyle(.plain)
    }

    private func append(_ digit: String) {
        guard pin.count < 4 else { return }
        errorText = ""
        pin.append(digit)
        if pin.count == 4 {
            verify()
        }
    }

    private func verify() {
        if app.verifyPin(pin) {
            pin = ""
            errorText = ""
            withAnimation { app.isLocked = false }
        } else {
            errorText = "PIN non corretto"
            pin = ""
        }
    }

    private func tryBiometric(force: Bool) async {
        guard app.biometricEnabled, BiometricAuth.isAvailable else { return }
        if !force {
            guard !didTryBiometric else { return }
            didTryBiometric = true
        }
        let success = await BiometricAuth.authenticate()
        if success {
            await MainActor.run {
                pin = ""
                errorText = ""
                withAnimation { app.isLocked = false }
            }
        }
    }
}
