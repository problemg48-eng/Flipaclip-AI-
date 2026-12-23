package com.example.ui.navigation

object Routes {
    const val SPLASH = "splash"
    const val SETUP = "setup"
    const val HOME = "home"
    const val PROJECTS = "projects"
    const val CREATE = "create"
    const val TEMPLATES = "templates"
    const val EDITOR = "editor/{projectId}"
    const val MY_AI = "my_ai"
    const val AI_CHAT = "ai_chat/{threadId}"
    const val SETTINGS = "settings"

    fun editor(projectId: String) = "editor/$projectId"
    fun aiChat(threadId: String) = "ai_chat/$threadId"
}
