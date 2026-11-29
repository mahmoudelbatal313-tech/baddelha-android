package com.example.data

import androidx.annotation.Keep
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.firebase.components.Component
import com.google.firebase.components.ComponentRegistrar
import com.google.firebase.iid.internal.FirebaseInstanceIdInternal

/**
 * Satisfies Firebase Functions' required FirebaseInstanceIdInternal component dependency
 * without bundling the deprecated firebase-iid SDK, preventing Play Services
 * TOO_MANY_REGISTRATIONS hard failures on startup.
 */
@Keep
class NoOpFirebaseInstanceIdRegistrar : ComponentRegistrar {
    override fun getComponents(): List<Component<*>> = listOf(
        Component.builder(FirebaseInstanceIdInternal::class.java)
            .factory { NoOpFirebaseInstanceIdInternal() }
            .build()
    )
}

private class NoOpFirebaseInstanceIdInternal : FirebaseInstanceIdInternal {
    override fun getId(): String = ""

    override fun getToken(): String? = null

    override fun getTokenTask(): Task<String> = Tasks.forResult("")

    override fun deleteToken(senderId: String, scope: String) {
        // No-op: FCM / legacy Instance ID registration is disabled.
    }

    override fun addNewTokenListener(listener: FirebaseInstanceIdInternal.NewTokenListener) {
        // No-op: FCM / legacy Instance ID registration is disabled.
    }
}
