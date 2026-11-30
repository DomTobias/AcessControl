package br.com.accesscontrol.security

import android.content.Context
import android.os.SystemClock
import br.com.accesscontrol.diag.AcLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Login local por ramal + senha do app, com bloqueio temporário após tentativas erradas. */
class SessionRepository(context: Context) {
    private val prefs = context.getSharedPreferences("session", Context.MODE_PRIVATE)
    private val _loggedIn = MutableStateFlow(prefs.getBoolean(KEY_LOGGED, false))
    val loggedIn: StateFlow<Boolean> = _loggedIn.asStateFlow()

    private var failures = 0
    private var lockedUntil = 0L

    sealed interface LoginResult {
        data object Ok : LoginResult
        data object NotProvisioned : LoginResult
        data object WrongCredentials : LoginResult
        data class LockedOut(val seconds: Int) : LoginResult
    }

    fun login(config: ProvisionedConfig?, extension: String, password: CharArray): LoginResult {
        if (config == null) return LoginResult.NotProvisioned
        val now = SystemClock.elapsedRealtime()
        if (now < lockedUntil) return LoginResult.LockedOut(((lockedUntil - now) / 1000 + 1).toInt())
        val ok = extension.trim() == config.extension && PasswordHasher.verify(password, config.appPassword)
        password.fill('\u0000')
        if (!ok) {
            failures++
            AcLog.w(AcLog.SEC, "Login recusado (tentativa $failures)")
            if (failures >= MAX_FAILURES) {
                lockedUntil = now + LOCK_MS
                failures = 0
                return LoginResult.LockedOut((LOCK_MS / 1000).toInt())
            }
            return LoginResult.WrongCredentials
        }
        failures = 0
        prefs.edit().putBoolean(KEY_LOGGED, true).apply()
        _loggedIn.value = true
        AcLog.i(AcLog.SEC, "Login ok (ramal ${config.extension})")
        return LoginResult.Ok
    }

    fun logout() {
        prefs.edit().putBoolean(KEY_LOGGED, false).apply()
        _loggedIn.value = false
    }

    private companion object {
        const val KEY_LOGGED = "logged_in"
        const val MAX_FAILURES = 5
        const val LOCK_MS = 30_000L
    }
}
