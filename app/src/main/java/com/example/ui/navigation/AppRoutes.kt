package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable object RouteDashboard
@Serializable object RoutePos
@Serializable object RouteOrders
@Serializable data class RouteOrderDetail(val orderId: String)
@Serializable object RouteMenu
@Serializable object RouteCustomers
@Serializable object RouteKitchen
@Serializable object RouteDeliveryPickup
@Serializable object RouteCalendar
@Serializable object RouteFinance
@Serializable object RouteInventory
@Serializable object RouteAdminSettings
