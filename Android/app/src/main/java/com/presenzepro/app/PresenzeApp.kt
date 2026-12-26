package com.presenzepro.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.presenzepro.app.app.AppSettings
import com.presenzepro.app.app.PresenzeViewModel
import com.presenzepro.app.data.AppData
import com.presenzepro.app.ui.components.ToastHost
import com.presenzepro.app.ui.screens.CalendarScreen
import com.presenzepro.app.ui.screens.CheckInScreen
import com.presenzepro.app.ui.screens.CoursesScreen
import com.presenzepro.app.ui.screens.DashboardDetailScreen
import com.presenzepro.app.ui.screens.DashboardScreen
import com.presenzepro.app.ui.screens.InstructorsScreen
import com.presenzepro.app.ui.screens.LocationsScreen
import com.presenzepro.app.ui.screens.LockScreen
import com.presenzepro.app.ui.screens.MemberDetailScreen
import com.presenzepro.app.ui.screens.MemberFormDialog
import com.presenzepro.app.ui.screens.MembersScreen
import com.presenzepro.app.ui.screens.MembershipsScreen
import com.presenzepro.app.ui.screens.MoreScreen
import com.presenzepro.app.ui.screens.OnboardingScreen
import com.presenzepro.app.ui.screens.PlansScreen
import com.presenzepro.app.ui.screens.ReportsScreen
import com.presenzepro.app.ui.screens.Screen
import com.presenzepro.app.ui.screens.SellMembershipDialog
import com.presenzepro.app.ui.screens.SellSingleEntryDialog
import com.presenzepro.app.ui.screens.SessionDetailScreen
import com.presenzepro.app.ui.screens.SettingsScreen
import com.presenzepro.app.ui.screens.StaffScreen
import com.presenzepro.app.ui.theme.AppTheme

/**
 * Radice dell'interfaccia (equivalente di RootView.swift + MainTabView):
 * onboarding -> blocco PIN/biometrico -> contenuto principale con 5 schede
 * e stack di navigazione indipendente per scheda.
 */
@Composable
fun PresenzeApp(vm: PresenzeViewModel) {
    val settings by vm.settings.collectAsState()
    val data by vm.data.collectAsState()
    val locked by vm.locked.collectAsState()
    val toast by vm.toast.message.collectAsState()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> vm.lockIfNeeded()
                Lifecycle.Event.ON_START -> vm.rescheduleNotifications()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        vm.seedIfNeeded()
        if (settings.onboardingCompleted) vm.lockIfNeeded()
    }

    var wasOnboardingCompleted by remember { mutableStateOf(settings.onboardingCompleted) }
    LaunchedEffect(settings.onboardingCompleted) {
        if (settings.onboardingCompleted && !wasOnboardingCompleted) {
            vm.seedIfNeeded()
        }
        wasOnboardingCompleted = settings.onboardingCompleted
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.background)
    ) {
        when {
            !settings.onboardingCompleted -> OnboardingScreen(vm)

            locked -> LockScreen(vm, settings)

            data == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = AppTheme.brand)
            }

            else -> MainTabs(
                vm = vm,
                data = data!!,
                settings = settings
            )
        }

        ToastHost(toast = toast, onDismiss = { vm.toast.dismiss() })
    }
}

private enum class MainTab(val title: String, val icon: ImageVector) {
    dashboard("Dashboard", Icons.Default.BarChart),
    checkIn("Check-in", Icons.Default.CheckCircle),
    calendar("Calendario", Icons.Default.CalendarMonth),
    members("Iscritti", Icons.Default.Group),
    more("Altro", Icons.Default.MoreHoriz)
}

@Composable
private fun MainTabs(
    vm: PresenzeViewModel,
    data: AppData,
    settings: AppSettings
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val stacks = remember { mutableStateMapOf<Int, List<Screen>>() }
    val currentStack = stacks[selectedTab].orEmpty()

    var showNewMember by remember { mutableStateOf(false) }
    var showSellEntry by remember { mutableStateOf(false) }
    var showSellMembership by remember { mutableStateOf(false) }

    fun push(screen: Screen) {
        stacks[selectedTab] = stacks[selectedTab].orEmpty() + screen
    }

    fun pop() {
        stacks[selectedTab] = stacks[selectedTab].orEmpty().dropLast(1)
    }

    BackHandler(enabled = currentStack.isNotEmpty()) {
        pop()
    }

    Scaffold(
        containerColor = AppTheme.background,
        bottomBar = {
            if (currentStack.isEmpty()) {
                NavigationBar(containerColor = AppTheme.card) {
                    MainTab.entries.forEachIndexed { index, tab ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            icon = { Icon(tab.icon, contentDescription = tab.title, modifier = Modifier.size(22.dp)) },
                            label = { Text(tab.title, fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = AppTheme.brand,
                                selectedTextColor = AppTheme.brand,
                                indicatorColor = AppTheme.brand.copy(alpha = 0.12f),
                                unselectedIconColor = AppTheme.secondaryText,
                                unselectedTextColor = AppTheme.secondaryText
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val detail = currentStack.lastOrNull()
            if (detail != null) {
                DetailScreen(
                    screen = detail,
                    vm = vm,
                    data = data,
                    settings = settings,
                    onBack = { pop() },
                    onOpen = { push(it) }
                )
            } else {
                when (MainTab.entries[selectedTab]) {
                    MainTab.dashboard -> DashboardScreen(
                        vm = vm,
                        data = data,
                        settings = settings,
                        onOpenMember = { push(Screen.MemberDetail(it)) },
                        onOpenSession = { push(Screen.SessionDetail(it)) },
                        onOpenDetail = { push(Screen.DashboardDetail(it)) },
                        onNewMember = { showNewMember = true },
                        onSellEntry = { showSellEntry = true },
                        onSellMembership = { showSellMembership = true }
                    )

                    MainTab.checkIn -> CheckInScreen(
                        vm = vm,
                        data = data,
                        settings = settings,
                        onOpenMember = { push(Screen.MemberDetail(it)) }
                    )

                    MainTab.calendar -> CalendarScreen(
                        vm = vm,
                        data = data,
                        settings = settings,
                        onOpenSession = { push(Screen.SessionDetail(it)) },
                        onManageCourses = { push(Screen.Courses) }
                    )

                    MainTab.members -> MembersScreen(
                        vm = vm,
                        data = data,
                        settings = settings,
                        onOpenMember = { push(Screen.MemberDetail(it)) },
                        onNewMember = { showNewMember = true }
                    )

                    MainTab.more -> MoreScreen(
                        data = data,
                        onOpen = { push(it) }
                    )
                }
            }
        }
    }

    if (showNewMember) {
        MemberFormDialog(
            vm = vm,
            data = data,
            settings = settings,
            member = null,
            onDismiss = { showNewMember = false }
        )
    }
    if (showSellEntry) {
        SellSingleEntryDialog(
            vm = vm,
            data = data,
            settings = settings,
            onDismiss = { showSellEntry = false }
        )
    }
    if (showSellMembership) {
        SellMembershipDialog(
            vm = vm,
            data = data,
            settings = settings,
            onDismiss = { showSellMembership = false }
        )
    }
}

@Composable
private fun DetailScreen(
    screen: Screen,
    vm: PresenzeViewModel,
    data: AppData,
    settings: AppSettings,
    onBack: () -> Unit,
    onOpen: (Screen) -> Unit
) {
    when (screen) {
        Screen.Reports -> ReportsScreen(vm, data, settings, onBack)
        Screen.Memberships -> MembershipsScreen(
            vm = vm,
            data = data,
            settings = settings,
            onBack = onBack,
            onOpenMember = { onOpen(Screen.MemberDetail(it)) }
        )
        Screen.Plans -> PlansScreen(vm, data, onBack)
        Screen.Courses -> CoursesScreen(vm, data, settings, onBack)
        Screen.Instructors -> InstructorsScreen(vm, data, onBack)
        Screen.Settings -> SettingsScreen(vm, data, settings, onBack, onOpen)
        Screen.Locations -> LocationsScreen(vm, data, settings, onBack)
        Screen.Staff -> StaffScreen(vm, data, onBack)
        is Screen.MemberDetail -> MemberDetailScreen(
            vm = vm,
            data = data,
            settings = settings,
            memberId = screen.memberId,
            onBack = onBack,
            onOpenSession = { onOpen(Screen.SessionDetail(it)) }
        )
        is Screen.SessionDetail -> SessionDetailScreen(
            vm = vm,
            data = data,
            settings = settings,
            sessionId = screen.sessionId,
            onBack = onBack,
            onOpenMember = { onOpen(Screen.MemberDetail(it)) }
        )
        is Screen.DashboardDetail -> DashboardDetailScreen(
            data = data,
            settings = settings,
            kind = screen.kind,
            onBack = onBack,
            onOpenMember = { onOpen(Screen.MemberDetail(it)) }
        )
    }
}
