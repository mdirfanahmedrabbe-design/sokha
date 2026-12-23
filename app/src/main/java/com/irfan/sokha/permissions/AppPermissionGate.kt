package com.irfan.sokha.permissions

object AppPermissionGate {
    @Volatile
    var isAllowed: ((String) -> Boolean)? = null
}