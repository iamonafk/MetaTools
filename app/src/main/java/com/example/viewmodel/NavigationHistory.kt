package com.example.viewmodel

/**
 * Direct deep-link destination inside MetaTools Settings so shortcuts
 * land immediately on their exact screen or nested section.
 */
enum class SettingsRouteTarget {
    ROOT,
    THEME_VARIANTS,
    PERSONALIZATION,
    TOOLS_MANAGEMENT,
    SETTINGS_MANAGEMENT,
    CATEGORIES_MANAGEMENT,
    APP_UI_PRESET,
    THEMES_APPEARANCE,
    DISPLAY_PREFERENCES
}

/**
 * Lightweight, duplicate-safe LIFO tab visit history stack.
 * Pushing an already-visited tab moves it to the top so Back always
 * traverses tabs in exact reverse order without loops.
 */
class TabHistoryStack(initialTab: AppTab = AppTab.FLAGS) {
    private val history = ArrayDeque<AppTab>().apply { addLast(initialTab) }

    val current: AppTab
        get() = history.lastOrNull() ?: AppTab.FLAGS

    val size: Int
        get() = history.size

    fun canPop(): Boolean = history.size > 1

    fun visit(tab: AppTab) {
        if (history.lastOrNull() == tab) return
        history.removeAll { it == tab }
        history.addLast(tab)
    }

    fun pop(): AppTab? {
        if (history.size <= 1) return null
        history.removeLast()
        return history.lastOrNull()
    }

    fun snapshot(): List<AppTab> = history.toList()

    fun reset(tab: AppTab = AppTab.FLAGS) {
        history.clear()
        history.addLast(tab)
    }
}
