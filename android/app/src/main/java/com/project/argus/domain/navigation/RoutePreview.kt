package com.project.argus.domain.navigation

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

sealed interface RoutePreview {
    data class Ready(val route: NavigationRoute) : RoutePreview
    data class Error(val message: String) : RoutePreview
}

class PreviewWalkingRoute(private val provider: RouteProvider?) {
    suspend operator fun invoke(from: String, to: String): RoutePreview {
        val start = from.trim()
        val end = to.trim()
        if (start.isEmpty() || end.isEmpty()) return RoutePreview.Error("Заполните оба адреса")
        if (start.equals(end, ignoreCase = true)) return samePoint()
        if (provider == null) return RoutePreview.Error("Онлайн-маршруты недоступны. Попробуйте демо-маршрут.")
        val origin = provider.geocodeDestination(start).getOrNull()
        currentCoroutineContext().ensureActive()
        if (origin == null) return RoutePreview.Error("Проверьте адрес отправления и подключение к сети")
        val destination = provider.geocodeDestination(end, focus = origin).getOrNull()
        currentCoroutineContext().ensureActive()
        if (destination == null) return RoutePreview.Error("Проверьте адрес назначения и подключение к сети")
        if (origin == destination) return samePoint()
        val route = provider.fetchWalkingRoute(origin, destination, end).getOrNull()
        currentCoroutineContext().ensureActive()
        return if (route == null || route.steps.isEmpty()) {
            RoutePreview.Error("Нет пешего маршрута. Проверьте сеть или измените адреса.")
        } else {
            RoutePreview.Ready(route)
        }
    }

    private fun samePoint() = RoutePreview.Error("Начало и конец совпадают. Уточните адреса.")
}
