package org.ppstazio.androidnotifhub.model

/**
 * App di cui intercettiamo le notifiche. I pacchetti vanno tenuti allineati con <queries> nel manifest.
 */
enum class SourceApp(val label: String, val packages: List<String>) {
    TELEGRAM(
        label = "Telegram",
        packages = listOf("org.telegram.messenger", "org.telegram.messenger.web", "org.telegram.messenger.beta"),
    ),
    WHATSAPP(
        label = "WhatsApp",
        packages = listOf("com.whatsapp", "com.whatsapp.w4b"),
    );

    companion object {
        fun fromPackage(packageName: String): SourceApp? = entries.firstOrNull { packageName in it.packages }
    }
}
