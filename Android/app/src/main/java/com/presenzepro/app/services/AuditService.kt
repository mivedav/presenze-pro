package com.presenzepro.app.services

import com.presenzepro.app.core.now
import com.presenzepro.app.data.AppDao
import com.presenzepro.app.data.AuditLogEntity

/** Registro attività (audit log) locale. */
object AuditService {
    suspend fun log(
        dao: AppDao,
        action: String,
        details: String,
        actor: String = "Sistema",
        at: Long = now()
    ) {
        dao.upsertAudit(
            AuditLogEntity(date = at, actor = actor.ifBlank { "Sistema" }, action = action, details = details)
        )
    }
}
