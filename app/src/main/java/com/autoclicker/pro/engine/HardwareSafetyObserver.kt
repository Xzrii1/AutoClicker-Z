package com.autoclicker.pro.engine

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import com.autoclicker.pro.domain.EngineState
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.Executor
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HardwareSafetyObserver @Inject constructor(
    @ApplicationContext private val context: Context,
    private val engine: GestureExecutionEngine
) {
    private var registered = false
    private var telephonyCallback: Any? = null
    private var legacyListener: PhoneStateListener? = null

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    val profile = engine.getActiveProfile()
                    if (profile?.stopOnScreenOff == true) {
                        engine.emergencyStop("Layar HP mati")
                    }
                }
                Intent.ACTION_SHUTDOWN -> {
                    if (engine.isRunning()) engine.emergencyStop("Perangkat dimatikan")
                }
            }
        }
    }

    fun register() {
        if (registered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SHUTDOWN)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            context.registerReceiver(receiver, filter)
        }
        registerTelephony()
        registered = true
    }

    fun unregister() {
        if (!registered) return
        runCatching { context.unregisterReceiver(receiver) }
        unregisterTelephony()
        registered = false
    }

    private fun registerTelephony() {
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return
        try {
            if (Build.VERSION.SDK_INT >= 31) {
                val cb = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                    override fun onCallStateChanged(state: Int) {
                        handleCallState(state)
                    }
                }
                val executor: Executor = context.mainExecutor
                tm.registerTelephonyCallback(executor, cb)
                telephonyCallback = cb
            } else {
                @Suppress("DEPRECATION")
                val listener = object : PhoneStateListener() {
                    @Deprecated("Deprecated in Java")
                    override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                        handleCallState(state)
                    }
                }
                @Suppress("DEPRECATION")
                tm.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
                legacyListener = listener
            }
        } catch (_: SecurityException) {
        } catch (_: Throwable) {
        }
    }

    private fun unregisterTelephony() {
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return
        try {
            if (Build.VERSION.SDK_INT >= 31) {
                (telephonyCallback as? TelephonyCallback)?.let { tm.unregisterTelephonyCallback(it) }
            } else {
                @Suppress("DEPRECATION")
                legacyListener?.let { tm.listen(it, PhoneStateListener.LISTEN_NONE) }
            }
        } catch (_: Throwable) {
        }
        telephonyCallback = null
        legacyListener = null
    }

    private fun handleCallState(state: Int) {
        val profile = engine.getActiveProfile() ?: return
        if (!profile.stopOnIncomingCall) return
        if (state == TelephonyManager.CALL_STATE_RINGING) {
            engine.emergencyStop("Panggilan telepon masuk")
        }
    }
}
