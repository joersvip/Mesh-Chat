package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
object Splash

@Serializable
object Home

@Serializable
object Nearby

@Serializable
data class PersonalChat(
    val peerUuid: String,
    val peerName: String
)

@Serializable
data class GroupChat(
    val groupId: String,
    val groupName: String
)

@Serializable
object Settings

@Serializable
object Profile
