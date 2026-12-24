// SPDX-License-Identifier: GPL-3.0-or-later
package com.example.data

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import java.util.Locale

enum class AppLanguage(val code: String, val label: String) {
    SYSTEM("system", "System (Auto)"),
    POLISH("pl", "Polski"),
    ENGLISH("en", "English"),
    GERMAN("de", "Deutsch"),
    FRENCH("fr", "Français"),
    SPANISH("es", "Español"),
    UKRAINIAN("uk", "Українська");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}

val LocalAppLanguage = compositionLocalOf { "en" }

@Composable
fun tr(pl: String, en: String, de: String = "", fr: String = "", es: String = "", uk: String = ""): String {
    val lang = LocalAppLanguage.current
    return when (lang) {
        "pl" -> pl
        "de" -> if (de.isNotBlank()) de else translateDynamic(pl, en, "de")
        "fr" -> if (fr.isNotBlank()) fr else translateDynamic(pl, en, "fr")
        "es" -> if (es.isNotBlank()) es else translateDynamic(pl, en, "es")
        "uk" -> if (uk.isNotBlank()) uk else translateDynamic(pl, en, "uk")
        else -> en
    }
}

private fun translateDynamic(pl: String, en: String, targetLang: String): String {
    val dict = when (targetLang) {
        "de" -> TRANSLATIONS_DE
        "fr" -> TRANSLATIONS_FR
        "es" -> TRANSLATIONS_ES
        "uk" -> TRANSLATIONS_UK
        else -> emptyMap()
    }
    dict[pl]?.let { return it }
    dict[en]?.let { return it }
    var out = pl
    WORD_MAP[targetLang]?.forEach { (from, to) ->
        out = out.replace(Regex("\\b" + Regex.escape(from) + "\\b", RegexOption.IGNORE_CASE), to)
    }
    return out
}

private val TRANSLATIONS_DE = mapOf(
    "Start" to "Start", "Silnik" to "Engine", "Profile" to "Profile", "Pliki" to "Dateien", "Ustawienia" to "Einstellungen",
    "Uruchom iOS" to "iOS starten", "Zatrzymaj sesję" to "Sitzung beenden", "Skanuj sprzęt" to "Hardware scannen",
    "Zastosuj profil" to "Profil anwenden", "Nowy profil" to "Neues Profil", "Importuj IPSW" to "IPSW importieren",
    "Importuj IPA" to "IPA importieren", "Zamknij" to "Schließen", "Zapisz" to "Speichern", "Anuluj" to "Abbrechen",
    "Usuń" to "Löschen", "Wyczyść" to "Leeren", "Kopiuj logi" to "Logs kopieren", "Zrzut ekranu" to "Bildschirmfoto",
    "Centrum sterowania" to "Kontrollzentrum", "Telemetria hosta" to "Host-Telemetrie", "Aktywny profil sprzętowy" to "Aktives Hardwareprofil",
    "Szybkie akcje" to "Schnellaktionen", "Dziennik zdarzeń" to "Ereignisprotokoll", "Silnik wirtualizacji" to "Virtualisierungs-Engine",
    "Gotowy" to "Bereit", "GOTOWY" to "BEREIT", "BRAK ROOTFS" to "KEIN ROOTFS", "BRAK BINARIÓW" to "KEINE BINÄRDATEIEN",
    "OBECNY" to "VORHANDEN", "BRAK" to "FEHLT", "Przejdź do plików" to "Zu den Dateien",
    "Obrazy IPSW i aplikacje IPA" to "IPSW-Abbilder & IPA-Apps",
    "Pobieraj prawdziwe obrazy z Apple CDN (api.ipsw.me) lub importuj lokalne .ipsw / .ipa" to "Echte Abbilder von Apple CDN (api.ipsw.me) herunterladen oder lokale .ipsw / .ipa importieren",
    "Lokalne obrazy IPSW" to "Lokale IPSW-Abbilder",
    "Wypakuj i przygotuj rootfs" to "Rootfs extrahieren und vorbereiten",
    "Zbadaj ZIP / BuildManifest" to "ZIP / BuildManifest prüfen",
    "Pakiety aplikacji IPA" to "IPA-Pakete", "Brak pakietów IPA" to "Keine IPA-Pakete",
    "Pobierz zgodny IPSW" to "Kompatibles IPSW herunterladen", "Pobierz z Apple CDN" to "Von Apple CDN herunterladen",
    "Nieobsługiwany IPSW" to "Nicht unterstütztes IPSW", "Pobieranie…" to "Wird heruntergeladen…",
    "Wyślij logi na e-mail" to "Logs per E-Mail senden", "Nadaj uprawnienia systemowe" to "Systemberechtigungen erteilen",
    "Automatycznie wysyłaj logi na e-mail przy błędzie" to "Logs bei Fehlern automatisch per E-Mail senden",
    "Wyczyść dziennik zdarzeń sjikernel" to "sjikernel-Ereignisprotokoll leeren",
    "Uruchamianie iOS…" to "iOS wird gestartet…", "Rootfs gotowy! Możesz uruchomić iOS." to "Rootfs bereit! iOS kann gestartet werden.",
    "Błąd rozpakowywania" to "Extraktionsfehler", "Zablokowano nieobsługiwany IPSW" to "Nicht unterstütztes IPSW blockiert",
    "Język" to "Sprache", "Wyświetlacz i odświeżanie" to "Anzeige & Bildwiederholrate",
    "Integracja Androida" to "Android-Integration", "Perferia i Kirin SoC" to "Peripherie & Kirin SoC",
    "O SjivoOS" to "Über SjivoOS", "Animacja" to "Animation", "Raport" to "Bericht", "Obrazy" to "Abbilder"
)

private val TRANSLATIONS_FR = mapOf(
    "Start" to "Accueil", "Silnik" to "Moteur", "Profile" to "Profils", "Pliki" to "Fichiers", "Ustawienia" to "Paramètres",
    "Uruchom iOS" to "Démarrer iOS", "Zatrzymaj sesję" to "Arrêter la session", "Skanuj sprzęt" to "Scanner le matériel",
    "Zastosuj profil" to "Appliquer le profil", "Nowy profil" to "Nouveau profil", "Importuj IPSW" to "Importer IPSW",
    "Importuj IPA" to "Importer IPA", "Zamknij" to "Fermer", "Zapisz" to "Enregistrer", "Anuluj" to "Annuler",
    "Usuń" to "Supprimer", "Wyczyść" to "Effacer", "Kopiuj logi" to "Copier les logs", "Zrzut ekranu" to "Capture d'écran",
    "Centrum sterowania" to "Centre de contrôle", "Telemetria hosta" to "Télémétrie de l'hôte", "Aktywny profil sprzętowy" to "Profil matériel actif",
    "Szybkie akcje" to "Actions rapides", "Dziennik zdarzeń" to "Journal des événements", "Silnik wirtualizacji" to "Moteur de virtualisation",
    "Gotowy" to "Prêt", "GOTOWY" to "PRÊT", "BRAK ROOTFS" to "AUCUN ROOTFS", "BRAK BINARIÓW" to "AUCUN BINAIRE",
    "OBECNY" to "PRÉSENT", "BRAK" to "ABSENT", "Przejdź do plików" to "Aller aux fichiers",
    "Obrazy IPSW i aplikacje IPA" to "Images IPSW et apps IPA",
    "Pobieraj prawdziwe obrazy z Apple CDN (api.ipsw.me) lub importuj lokalne .ipsw / .ipa" to "Télécharger de vraies images depuis Apple CDN (api.ipsw.me) ou importer un .ipsw / .ipa local",
    "Lokalne obrazy IPSW" to "Images IPSW locales",
    "Wypakuj i przygotuj rootfs" to "Extraire et préparer rootfs",
    "Zbadaj ZIP / BuildManifest" to "Inspecter ZIP / BuildManifest",
    "Pakiety aplikacji IPA" to "Paquets IPA", "Brak pakietów IPA" to "Aucun paquet IPA",
    "Pobierz zgodny IPSW" to "Télécharger l'IPSW compatible", "Pobierz z Apple CDN" to "Télécharger depuis Apple CDN",
    "Nieobsługiwany IPSW" to "IPSW non pris en charge", "Pobieranie…" to "Téléchargement…",
    "Wyślij logi na e-mail" to "Envoyer les logs par e-mail", "Nadaj uprawnienia systemowe" to "Accorder les permissions système",
    "Automatycznie wysyłaj logi na e-mail przy błędzie" to "Envoyer automatiquement les logs en cas d'erreur",
    "Wyczyść dziennik zdarzeń sjikernel" to "Effacer le journal sjikernel",
    "Uruchamianie iOS…" to "Démarrage d'iOS…", "Rootfs gotowy! Możesz uruchomić iOS." to "Rootfs prêt ! Vous pouvez démarrer iOS.",
    "Błąd rozpakowywania" to "Erreur d'extraction", "Zablokowano nieobsługiwany IPSW" to "IPSW non pris en charge bloqué",
    "Język" to "Langue", "Wyświetlacz i odświeżanie" to "Affichage & fréquence",
    "Integracja Androida" to "Intégration Android", "Perferia i Kirin SoC" to "Périphériques & Kirin SoC",
    "O SjivoOS" to "À propos de SjivoOS", "Animacja" to "Animation", "Raport" to "Rapport", "Obrazy" to "Images"
)

private val TRANSLATIONS_ES = mapOf(
    "Start" to "Inicio", "Silnik" to "Motor", "Profile" to "Perfiles", "Pliki" to "Archivos", "Ustawienia" to "Ajustes",
    "Uruchom iOS" to "Iniciar iOS", "Zatrzymaj sesję" to "Detener sesión", "Skanuj sprzęt" to "Escanear hardware",
    "Zastosuj profil" to "Aplicar perfil", "Nowy profil" to "Nuevo perfil", "Importuj IPSW" to "Importar IPSW",
    "Importuj IPA" to "Importar IPA", "Zamknij" to "Cerrar", "Zapisz" to "Guardar", "Anuluj" to "Cancelar",
    "Usuń" to "Eliminar", "Wyczyść" to "Limpiar", "Kopiuj logi" to "Copiar registros", "Zrzut ekranu" to "Captura",
    "Centrum sterowania" to "Centro de control", "Telemetria hosta" to "Telemetría del host", "Aktywny profil sprzętowy" to "Perfil de hardware activo",
    "Szybkie akcje" to "Acciones rápidas", "Dziennik zdarzeń" to "Registro de eventos", "Silnik wirtualizacji" to "Motor de virtualización",
    "Gotowy" to "Listo", "GOTOWY" to "LISTO", "BRAK ROOTFS" to "SIN ROOTFS", "BRAK BINARIÓW" to "SIN BINARIOS",
    "OBECNY" to "PRESENTE", "BRAK" to "AUSENTE", "Przejdź do plików" to "Ir a archivos",
    "Obrazy IPSW i aplikacje IPA" to "Imágenes IPSW y apps IPA",
    "Pobieraj prawdziwe obrazy z Apple CDN (api.ipsw.me) lub importuj lokalne .ipsw / .ipa" to "Descarga imágenes reales de Apple CDN (api.ipsw.me) o importa .ipsw / .ipa local",
    "Lokalne obrazy IPSW" to "Imágenes IPSW locales",
    "Wypakuj i przygotuj rootfs" to "Extraer y preparar rootfs",
    "Zbadaj ZIP / BuildManifest" to "Inspeccionar ZIP / BuildManifest",
    "Pakiety aplikacji IPA" to "Paquetes IPA", "Brak pakietów IPA" to "Sin paquetes IPA",
    "Pobierz zgodny IPSW" to "Descargar IPSW compatible", "Pobierz z Apple CDN" to "Descargar de Apple CDN",
    "Nieobsługiwany IPSW" to "IPSW no compatible", "Pobieranie…" to "Descargando…",
    "Wyślij logi na e-mail" to "Enviar logs por correo", "Nadaj uprawnienia systemowe" to "Conceder permisos del sistema",
    "Automatycznie wysyłaj logi na e-mail przy błędzie" to "Enviar logs automáticamente ante errores",
    "Wyczyść dziennik zdarzeń sjikernel" to "Limpiar registro sjikernel",
    "Uruchamianie iOS…" to "Iniciando iOS…", "Rootfs gotowy! Możesz uruchomić iOS." to "¡Rootfs listo! Puedes iniciar iOS.",
    "Błąd rozpakowywania" to "Error de extracción", "Zablokowano nieobsługiwany IPSW" to "IPSW no compatible bloqueado",
    "Język" to "Idioma", "Wyświetlacz i odświeżanie" to "Pantalla y refresco",
    "Integracja Androida" to "Integración de Android", "Perferia i Kirin SoC" to "Periféricos y Kirin SoC",
    "O SjivoOS" to "Acerca de SjivoOS", "Animacja" to "Animación", "Raport" to "Informe", "Obrazy" to "Imágenes"
)

private val TRANSLATIONS_UK = mapOf(
    "Start" to "Головна", "Silnik" to "Двигун", "Profile" to "Профілі", "Pliki" to "Файли", "Ustawienia" to "Налаштування",
    "Uruchom iOS" to "Запустити iOS", "Zatrzymaj sesję" to "Завершити сесію", "Skanuj sprzęт" to "Сканувати обладнання",
    "Skanuj sprzęt" to "Сканувати обладнання",
    "Zastosuj profil" to "Застосувати профіль", "Nowy profil" to "Новий профіль", "Importuj IPSW" to "Імпорт IPSW",
    "Importuj IPA" to "Імпорт IPA", "Zamknij" to "Закрити", "Zapisz" to "Зберегти", "Anuluj" to "Скасувати",
    "Usuń" to "Видалити", "Wyczyść" to "Очистити", "Kopiuj logi" to "Копіювати логи", "Zrzut ekranu" to "Знімок екрана",
    "Centrum sterowania" to "Центр керування", "Telemetria hosta" to "Телеметрія хоста", "Aktywny profil sprzętowy" to "Активний профіль обладнання",
    "Szybkie akcje" to "Швидкі дії", "Dziennik zdarzeń" to "Журнал подій", "Silnik wirtualizacji" to "Двигун віртуалізації",
    "Gotowy" to "Готово", "GOTOWY" to "ГОТОВО", "BRAK ROOTFS" to "НЕМАЄ ROOTFS", "BRAK BINARIÓW" to "НЕМАЄ БІНАРНИХ ФАЙЛІВ",
    "OBECNY" to "ПРИСУТНІЙ", "BRAK" to "ВІДСУТНІЙ", "Przejdź do plików" to "До файлів",
    "Obrazy IPSW i aplikacje IPA" to "Образи IPSW та застосунки IPA",
    "Pobieraj prawdziwe obrazy z Apple CDN (api.ipsw.me) lub importuj lokalne .ipsw / .ipa" to "Завантажуйте офіційні образи з Apple CDN (api.ipsw.me) або імпортуйте локальні .ipsw / .ipa",
    "Lokalne obrazy IPSW" to "Локальні образи IPSW",
    "Wypakuj i przygotuj rootfs" to "Розпакувати та підготувати rootfs",
    "Zbadaj ZIP / BuildManifest" to "Перевірити ZIP / BuildManifest",
    "Pakiety aplikacji IPA" to "Пакети IPA", "Brak pakietów IPA" to "Немає пакетів IPA",
    "Pobierz zgodny IPSW" to "Завантажити сумісний IPSW", "Pobierz z Apple CDN" to "Завантажити з Apple CDN",
    "Nieobsługiwany IPSW" to "Непідтримуваний IPSW", "Pobieranie…" to "Завантаження…",
    "Wyślij logi na e-mail" to "Надіслати логи поштою", "Nadaj uprawnienia systemowe" to "Надати системні дозволи",
    "Automatycznie wysyłaj logi na e-mail przy błędzie" to "Автоматично надсилати логи при помилці",
    "Wyczyść dziennik zdarzeń sjikernel" to "Очистити журнал sjikernel",
    "Uruchamianie iOS…" to "Запуск iOS…", "Rootfs gotowy! Możesz uruchomić iOS." to "Rootfs готовий! Можна запустити iOS.",
    "Błąd rozpakowywania" to "Помилка розпакування", "Zablokowano nieobsługiwany IPSW" to "Непідтримуваний IPSW заблоковано",
    "Język" to "Мова", "Wyświetlacz i odświeżanie" to "Дисплей та частота",
    "Integracja Androida" to "Інтеграція Android", "Perferia i Kirin SoC" to "Периферія та Kirin SoC",
    "O SjivoOS" to "Про SjivoOS", "Animacja" to "Анімація", "Raport" to "Звіт", "Obrazy" to "Образи"
)

private val WORD_MAP = mapOf(
    "de" to mapOf("uruchom" to "starte", "pobierz" to "lade herunter", "zapisz" to "speichern", "usuń" to "löschen", "błąd" to "Fehler", "gotowy" to "bereit", "plik" to "Datei", "pliki" to "Dateien", "obraz" to "Abbild", "obrazy" to "Abbilder", "ustawienia" to "Einstellungen", "system" to "System", "się" to "", "nie" to "nicht", "i" to "und", "z" to "mit", "na" to "auf", "do" to "zu"),
    "fr" to mapOf("uruchom" to "démarre", "pobierz" to "télécharge", "zapisz" to "enregistrer", "usuń" to "supprimer", "błąd" to "erreur", "gotowy" to "prêt", "plik" to "fichier", "pliki" to "fichiers", "obraz" to "image", "obrazy" to "images", "ustawienia" to "paramètres", "system" to "système", "się" to "", "nie" to "ne pas", "i" to "et", "z" to "avec", "na" to "sur", "do" to "vers"),
    "es" to mapOf("uruchom" to "inicia", "pobierz" to "descarga", "zapisz" to "guardar", "usuń" to "eliminar", "błąd" to "error", "gotowy" to "listo", "plik" to "archivo", "pliki" to "archivos", "obraz" to "imagen", "obrazy" to "imágenes", "ustawienia" to "ajustes", "system" to "sistema", "się" to "", "nie" to "no", "i" to "y", "z" to "con", "na" to "en", "do" to "a"),
    "uk" to mapOf("uruchom" to "запусти", "pobierz" to "завантаж", "zapisz" to "зберегти", "usuń" to "видалити", "błąd" to "помилка", "gotowy" to "готово", "plik" to "файл", "pliki" to "файли", "obraz" to "образ", "obrazy" to "образи", "ustawienia" to "налаштування", "system" to "система", "się" to "", "nie" to "не", "i" to "і", "z" to "з", "na" to "на", "do" to "до")
)

object AppLanguageManager {
    private const val PREFS_NAME = "sjivo_language_prefs"
    private const val KEY_LANGUAGE = "app_language"

    fun load(context: Context): AppLanguage {
        val code = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANGUAGE, AppLanguage.SYSTEM.code)
        return AppLanguage.fromCode(code)
    }

    fun save(context: Context, language: AppLanguage) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANGUAGE, language.code)
            .apply()
    }

    fun resolveCode(language: AppLanguage, systemLocale: Locale = deviceSystemLocale()): String {
        return when (language) {
            AppLanguage.POLISH -> "pl"
            AppLanguage.ENGLISH -> "en"
            AppLanguage.GERMAN -> "de"
            AppLanguage.FRENCH -> "fr"
            AppLanguage.SPANISH -> "es"
            AppLanguage.UKRAINIAN -> "uk"
            AppLanguage.SYSTEM -> {
                val sys = systemLocale.language.lowercase()
                when {
                    sys.startsWith("pl") -> "pl"
                    sys.startsWith("de") -> "de"
                    sys.startsWith("fr") -> "fr"
                    sys.startsWith("es") -> "es"
                    sys.startsWith("uk") -> "uk"
                    else -> "en"
                }
            }
        }
    }

    fun wrapContext(base: Context, language: AppLanguage): Context {
        val code = resolveCode(language, deviceSystemLocale())
        val locale = Locale.forLanguageTag(code)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }

    fun wrapActivityContext(base: Context, language: AppLanguage): Context {
        val localizedConfigContext = wrapContext(base, language)
        val localizedResources = localizedConfigContext.resources
        return object : ContextWrapper(base) {
            override fun getResources(): Resources = localizedResources
        }
    }

    private fun deviceSystemLocale(): Locale {
        val sysLocales = Resources.getSystem().configuration.locales
        return if (!sysLocales.isEmpty) sysLocales[0] else Locale.getDefault()
    }
}
