package com.example.sonicdialer.theme

import org.json.JSONArray
import org.json.JSONObject

enum class AfterAnswerBehavior(val label: String, val description: String) {
  COMPACT_ONGOING(
    label = "Compact Ongoing",
    description = "Switch to a compact ongoing-call notification with mute, speaker & end controls"
  ),
  DYNAMIC_ISLAND_ONGOING(
    label = "Dynamic Island",
    description = "Continue the call in the floating Dynamic Island pill plus required ongoing notification"
  ),
  EXPANDABLE_ONGOING(
    label = "Expandable Card",
    description = "Keep an expandable ongoing-call notification ready with timer and quick actions"
  ),
  FULL_SCREEN_ACTIVE(
    label = "Full Screen Active",
    description = "Keep the full-screen active call experience open after answering"
  )
}

data class CallExperienceProfile(
  val id: String,
  val name: String,
  val enabled: Boolean = true,
  val primaryMode: IncomingCallDisplayMode = IncomingCallDisplayMode.FULL_SCREEN,
  val showIncomingNotificationBanner: Boolean = true,
  val afterAnswerBehavior: AfterAnswerBehavior = AfterAnswerBehavior.EXPANDABLE_ONGOING,
  val fullScreen: IncomingModeProfile = IncomingModeProfile(IncomingCallDisplayMode.FULL_SCREEN),
  val dynamicIsland: IncomingModeProfile = IncomingModeProfile(IncomingCallDisplayMode.DYNAMIC_ISLAND),
  val notificationStyle: IncomingModeProfile = IncomingModeProfile(IncomingCallDisplayMode.NOTIFICATION_STYLE),
  val customBgColorArgb: Long? = null,
  val customAccentColorArgb: Long? = null,
  val customFontId: String = "",
  val animationTarget: AnimationEventTarget = AnimationEventTarget.INCOMING_CALL
) {
  val isDynamicIslandOnly: Boolean
    get() = primaryMode == IncomingCallDisplayMode.DYNAMIC_ISLAND && !showIncomingNotificationBanner

  fun profileFor(mode: IncomingCallDisplayMode): IncomingModeProfile = when (mode) {
    IncomingCallDisplayMode.FULL_SCREEN -> fullScreen
    IncomingCallDisplayMode.DYNAMIC_ISLAND -> dynamicIsland
    IncomingCallDisplayMode.NOTIFICATION_STYLE -> notificationStyle
  }

  fun activeModeProfile(): IncomingModeProfile = profileFor(primaryMode)

  fun withModeProfile(profile: IncomingModeProfile): CallExperienceProfile {
    val clean = IncomingModeProfile.sanitize(profile)
    return when (clean.mode) {
      IncomingCallDisplayMode.FULL_SCREEN -> copy(fullScreen = clean)
      IncomingCallDisplayMode.DYNAMIC_ISLAND -> copy(dynamicIsland = clean)
      IncomingCallDisplayMode.NOTIFICATION_STYLE -> copy(notificationStyle = clean)
    }
  }

  companion object {
    fun sanitize(raw: CallExperienceProfile): CallExperienceProfile {
      val cleanId = raw.id.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_").take(36).ifBlank { "profile" }
      val cleanName = raw.name.trim().take(36).ifBlank { "Call Profile" }
      return raw.copy(
        id = cleanId,
        name = cleanName,
        fullScreen = IncomingModeProfile.sanitize(raw.fullScreen.copy(mode = IncomingCallDisplayMode.FULL_SCREEN)),
        dynamicIsland = IncomingModeProfile.sanitize(raw.dynamicIsland.copy(mode = IncomingCallDisplayMode.DYNAMIC_ISLAND)),
        notificationStyle = IncomingModeProfile.sanitize(raw.notificationStyle.copy(mode = IncomingCallDisplayMode.NOTIFICATION_STYLE)),
        customFontId = raw.customFontId.trim().take(80)
      )
    }
  }
}

data class ForegroundAppGroup(
  val id: String,
  val name: String,
  val enabled: Boolean = true,
  val assignedPackages: Set<String> = emptySet(),
  val profile: CallExperienceProfile
) {
  companion object {
    const val GROUP_1_ID = "group_1"
    const val GROUP_2_ID = "group_2"
    private const val MAX_PACKAGES_PER_GROUP = 120

    fun sanitize(raw: ForegroundAppGroup): ForegroundAppGroup {
      val cleanPkgs = raw.assignedPackages
        .map { it.trim() }
        .filter { it.isNotBlank() && it.length <= 160 && !it.contains(" ") }
        .take(MAX_PACKAGES_PER_GROUP)
        .toSet()
      val cleanName = raw.name.trim().take(36).ifBlank {
        if (raw.id == GROUP_2_ID) "Group 2 • Focus" else "Group 1 • Social"
      }
      return raw.copy(
        id = if (raw.id == GROUP_2_ID) GROUP_2_ID else GROUP_1_ID,
        name = cleanName,
        assignedPackages = cleanPkgs,
        profile = CallExperienceProfile.sanitize(raw.profile)
      )
    }
  }
}

data class CallExperienceStudioConfig(
  val foregroundDetectionEnabled: Boolean = false,
  val defaultProfile: CallExperienceProfile = defaultFallbackProfile(),
  val group1: ForegroundAppGroup = defaultGroup1(),
  val group2: ForegroundAppGroup = defaultGroup2()
) {
  fun resolveProfileForPackage(packageName: String?): CallExperienceProfile {
    if (!foregroundDetectionEnabled || packageName.isNullOrBlank()) return defaultProfile
    val pkg = packageName.trim()
    if (group1.enabled && pkg in group1.assignedPackages && group1.profile.enabled) {
      return group1.profile
    }
    if (group2.enabled && pkg in group2.assignedPackages && group2.profile.enabled) {
      return group2.profile
    }
    return defaultProfile
  }

  fun resolveGroupIdForPackage(packageName: String?): String? {
    if (packageName.isNullOrBlank()) return null
    val pkg = packageName.trim()
    return when {
      pkg in group1.assignedPackages -> ForegroundAppGroup.GROUP_1_ID
      pkg in group2.assignedPackages -> ForegroundAppGroup.GROUP_2_ID
      else -> null
    }
  }

  fun findConflictingGroup(targetGroupId: String, packageName: String): ForegroundAppGroup? {
    val pkg = packageName.trim()
    if (pkg.isBlank()) return null
    return when (targetGroupId) {
      ForegroundAppGroup.GROUP_1_ID -> if (pkg in group2.assignedPackages) group2 else null
      ForegroundAppGroup.GROUP_2_ID -> if (pkg in group1.assignedPackages) group1 else null
      else -> null
    }
  }

  /**
   * Assigns [packageName] exclusively to [targetGroupId], automatically removing it from the
   * other group so an app never belongs to both groups at the same time.
   */
  fun assignPackageExclusively(targetGroupId: String, packageName: String): CallExperienceStudioConfig {
    val pkg = packageName.trim()
    if (pkg.isBlank()) return this
    return when (targetGroupId) {
      ForegroundAppGroup.GROUP_1_ID -> copy(
        group1 = ForegroundAppGroup.sanitize(group1.copy(assignedPackages = group1.assignedPackages + pkg)),
        group2 = group2.copy(assignedPackages = group2.assignedPackages - pkg)
      )
      ForegroundAppGroup.GROUP_2_ID -> copy(
        group1 = group1.copy(assignedPackages = group1.assignedPackages - pkg),
        group2 = ForegroundAppGroup.sanitize(group2.copy(assignedPackages = group2.assignedPackages + pkg))
      )
      else -> this
    }
  }

  fun removePackageFromGroup(targetGroupId: String, packageName: String): CallExperienceStudioConfig {
    val pkg = packageName.trim()
    return when (targetGroupId) {
      ForegroundAppGroup.GROUP_1_ID -> copy(
        group1 = group1.copy(assignedPackages = group1.assignedPackages - pkg)
      )
      ForegroundAppGroup.GROUP_2_ID -> copy(
        group2 = group2.copy(assignedPackages = group2.assignedPackages - pkg)
      )
      else -> this
    }
  }

  fun groupById(groupId: String): ForegroundAppGroup? = when (groupId) {
    ForegroundAppGroup.GROUP_1_ID -> group1
    ForegroundAppGroup.GROUP_2_ID -> group2
    else -> null
  }

  fun withUpdatedProfile(profileId: String, profile: CallExperienceProfile): CallExperienceStudioConfig {
    val clean = CallExperienceProfile.sanitize(profile)
    return when (profileId) {
      group1.profile.id, ForegroundAppGroup.GROUP_1_ID -> copy(group1 = group1.copy(profile = clean))
      group2.profile.id, ForegroundAppGroup.GROUP_2_ID -> copy(group2 = group2.copy(profile = clean))
      else -> copy(defaultProfile = clean)
    }
  }

  fun toLegacyIncomingPresentation(): IncomingCallPresentationConfig = IncomingCallPresentationConfig(
    activeMode = defaultProfile.primaryMode,
    fullScreen = defaultProfile.fullScreen,
    dynamicIsland = defaultProfile.dynamicIsland,
    notificationStyle = defaultProfile.notificationStyle
  )

  companion object {
    const val DEFAULT_PROFILE_ID = "default_profile"
    const val GROUP_1_PROFILE_ID = "group_1_profile"
    const val GROUP_2_PROFILE_ID = "group_2_profile"

    fun defaultFallbackProfile(): CallExperienceProfile = CallExperienceProfile(
      id = DEFAULT_PROFILE_ID,
      name = "Default Experience",
      enabled = true,
      primaryMode = IncomingCallDisplayMode.FULL_SCREEN,
      showIncomingNotificationBanner = true,
      afterAnswerBehavior = AfterAnswerBehavior.EXPANDABLE_ONGOING
    )

    fun defaultGroup1(): ForegroundAppGroup = ForegroundAppGroup(
      id = ForegroundAppGroup.GROUP_1_ID,
      name = "Group 1 • Full Screen",
      enabled = true,
      assignedPackages = emptySet(),
      profile = CallExperienceProfile(
        id = GROUP_1_PROFILE_ID,
        name = "Group 1 Profile",
        enabled = true,
        primaryMode = IncomingCallDisplayMode.FULL_SCREEN,
        showIncomingNotificationBanner = true,
        afterAnswerBehavior = AfterAnswerBehavior.FULL_SCREEN_ACTIVE
      )
    )

    fun defaultGroup2(): ForegroundAppGroup = ForegroundAppGroup(
      id = ForegroundAppGroup.GROUP_2_ID,
      name = "Group 2 • Island Only",
      enabled = true,
      assignedPackages = emptySet(),
      profile = CallExperienceProfile(
        id = GROUP_2_PROFILE_ID,
        name = "Group 2 Profile",
        enabled = true,
        primaryMode = IncomingCallDisplayMode.DYNAMIC_ISLAND,
        showIncomingNotificationBanner = false,
        afterAnswerBehavior = AfterAnswerBehavior.DYNAMIC_ISLAND_ONGOING,
        dynamicIsland = IncomingModeProfile(
          mode = IncomingCallDisplayMode.DYNAMIC_ISLAND,
          bgAlpha = 0.88f,
          cornerRadiusDp = 30
        )
      )
    )

    fun fromLegacy(legacy: IncomingCallPresentationConfig): CallExperienceStudioConfig {
      val defaultAfterAnswer = when (legacy.activeMode) {
        IncomingCallDisplayMode.FULL_SCREEN -> AfterAnswerBehavior.FULL_SCREEN_ACTIVE
        IncomingCallDisplayMode.DYNAMIC_ISLAND -> AfterAnswerBehavior.DYNAMIC_ISLAND_ONGOING
        IncomingCallDisplayMode.NOTIFICATION_STYLE -> AfterAnswerBehavior.COMPACT_ONGOING
      }
      return sanitize(
        CallExperienceStudioConfig(
          foregroundDetectionEnabled = false,
          defaultProfile = CallExperienceProfile(
            id = DEFAULT_PROFILE_ID,
            name = "Default Experience",
            enabled = true,
            primaryMode = legacy.activeMode,
            showIncomingNotificationBanner = true,
            afterAnswerBehavior = defaultAfterAnswer,
            fullScreen = legacy.fullScreen,
            dynamicIsland = legacy.dynamicIsland,
            notificationStyle = legacy.notificationStyle
          ),
          group1 = defaultGroup1().copy(
            profile = defaultGroup1().profile.copy(
              fullScreen = legacy.fullScreen,
              dynamicIsland = legacy.dynamicIsland,
              notificationStyle = legacy.notificationStyle
            )
          ),
          group2 = defaultGroup2().copy(
            profile = defaultGroup2().profile.copy(
              fullScreen = legacy.fullScreen,
              dynamicIsland = legacy.dynamicIsland,
              notificationStyle = legacy.notificationStyle
            )
          )
        )
      )
    }

    fun sanitize(raw: CallExperienceStudioConfig): CallExperienceStudioConfig {
      val g1 = ForegroundAppGroup.sanitize(raw.group1.copy(id = ForegroundAppGroup.GROUP_1_ID))
      val dedupG2Pkgs = raw.group2.assignedPackages - g1.assignedPackages
      val g2 = ForegroundAppGroup.sanitize(
        raw.group2.copy(
          id = ForegroundAppGroup.GROUP_2_ID,
          assignedPackages = dedupG2Pkgs
        )
      )
      return raw.copy(
        defaultProfile = CallExperienceProfile.sanitize(raw.defaultProfile.copy(id = DEFAULT_PROFILE_ID)),
        group1 = g1,
        group2 = g2
      )
    }
  }
}

object CallExperienceSerializer {
  private fun modeProfileToJson(p: IncomingModeProfile): JSONObject = JSONObject().apply {
    put("mode", p.mode.name)
    put("widthFraction", p.widthFraction.toDouble())
    put("heightDp", p.heightDp)
    put("topOffsetDp", p.topOffsetDp)
    put("cornerRadiusDp", p.cornerRadiusDp)
    put("marginDp", p.marginDp)
    put("paddingDp", p.paddingDp)
    p.bgColorArgb?.let { put("bgColor", ThemeJsonSerializer.argbToHex(it)) }
    p.accentColorArgb?.let { put("accentColor", ThemeJsonSerializer.argbToHex(it)) }
    put("bgAlpha", p.bgAlpha.toDouble())
    put("blurDp", p.blurDp.toDouble())
    put("showCallerPhoto", p.showCallerPhoto)
    put("showCallerNumber", p.showCallerNumber)
    put("showSimBadge", p.showSimBadge)
    put("showSpamBadge", p.showSpamBadge)
    put("showQuickSms", p.showQuickSms)
    put("compactActionsOnly", p.compactActionsOnly)
    put("privacyHideNumber", p.privacyHideNumber)
    put("ringRippleEnabled", p.ringRippleEnabled)
    put("buttonLayoutStyle", p.buttonLayoutStyle)
  }

  private fun modeProfileFromJson(mode: IncomingCallDisplayMode, obj: JSONObject?): IncomingModeProfile {
    if (obj == null) return IncomingModeProfile(mode)
    return IncomingModeProfile.sanitize(
      IncomingModeProfile(
        mode = mode,
        widthFraction = obj.optDouble("widthFraction", 0.94).toFloat(),
        heightDp = obj.optInt("heightDp", if (mode == IncomingCallDisplayMode.DYNAMIC_ISLAND) 92 else 148),
        topOffsetDp = obj.optInt("topOffsetDp", 16),
        cornerRadiusDp = obj.optInt("cornerRadiusDp", if (mode == IncomingCallDisplayMode.FULL_SCREEN) 0 else 28),
        marginDp = obj.optInt("marginDp", if (mode == IncomingCallDisplayMode.FULL_SCREEN) 0 else 12),
        paddingDp = obj.optInt("paddingDp", 16),
        bgColorArgb = obj.optString("bgColor", "").takeIf { it.isNotBlank() }
          ?.let { ThemeJsonSerializer.parseHexColor(it, 0xFF0A101AL) },
        accentColorArgb = obj.optString("accentColor", "").takeIf { it.isNotBlank() }
          ?.let { ThemeJsonSerializer.parseHexColor(it, 0xFF64D2FFL) },
        bgAlpha = obj.optDouble("bgAlpha", 0.92).toFloat(),
        blurDp = obj.optDouble("blurDp", 16.0).toFloat(),
        showCallerPhoto = obj.optBoolean("showCallerPhoto", true),
        showCallerNumber = obj.optBoolean("showCallerNumber", true),
        showSimBadge = obj.optBoolean("showSimBadge", true),
        showSpamBadge = obj.optBoolean("showSpamBadge", true),
        showQuickSms = obj.optBoolean("showQuickSms", true),
        compactActionsOnly = obj.optBoolean("compactActionsOnly", mode == IncomingCallDisplayMode.NOTIFICATION_STYLE),
        privacyHideNumber = obj.optBoolean("privacyHideNumber", false),
        ringRippleEnabled = obj.optBoolean("ringRippleEnabled", true),
        buttonLayoutStyle = obj.optString("buttonLayoutStyle", "SIDE_BY_SIDE")
      )
    )
  }

  private fun profileToJson(p: CallExperienceProfile): JSONObject = JSONObject().apply {
    put("id", p.id)
    put("name", p.name)
    put("enabled", p.enabled)
    put("primaryMode", p.primaryMode.name)
    put("showIncomingNotificationBanner", p.showIncomingNotificationBanner)
    put("afterAnswerBehavior", p.afterAnswerBehavior.name)
    put("fullScreen", modeProfileToJson(p.fullScreen))
    put("dynamicIsland", modeProfileToJson(p.dynamicIsland))
    put("notificationStyle", modeProfileToJson(p.notificationStyle))
    p.customBgColorArgb?.let { put("customBgColor", ThemeJsonSerializer.argbToHex(it)) }
    p.customAccentColorArgb?.let { put("customAccentColor", ThemeJsonSerializer.argbToHex(it)) }
    put("customFontId", p.customFontId)
    put("animationTarget", p.animationTarget.name)
  }

  private fun profileFromJson(obj: JSONObject?, fallback: CallExperienceProfile): CallExperienceProfile {
    if (obj == null) return fallback
    val mode = runCatching {
      IncomingCallDisplayMode.valueOf(obj.optString("primaryMode", fallback.primaryMode.name))
    }.getOrDefault(fallback.primaryMode)
    val afterAnswer = runCatching {
      AfterAnswerBehavior.valueOf(obj.optString("afterAnswerBehavior", fallback.afterAnswerBehavior.name))
    }.getOrDefault(fallback.afterAnswerBehavior)
    val anim = runCatching {
      AnimationEventTarget.valueOf(obj.optString("animationTarget", fallback.animationTarget.name))
    }.getOrDefault(fallback.animationTarget)
    return CallExperienceProfile.sanitize(
      CallExperienceProfile(
        id = obj.optString("id", fallback.id),
        name = obj.optString("name", fallback.name),
        enabled = obj.optBoolean("enabled", fallback.enabled),
        primaryMode = mode,
        showIncomingNotificationBanner = obj.optBoolean("showIncomingNotificationBanner", fallback.showIncomingNotificationBanner),
        afterAnswerBehavior = afterAnswer,
        fullScreen = modeProfileFromJson(IncomingCallDisplayMode.FULL_SCREEN, obj.optJSONObject("fullScreen")),
        dynamicIsland = modeProfileFromJson(IncomingCallDisplayMode.DYNAMIC_ISLAND, obj.optJSONObject("dynamicIsland")),
        notificationStyle = modeProfileFromJson(IncomingCallDisplayMode.NOTIFICATION_STYLE, obj.optJSONObject("notificationStyle")),
        customBgColorArgb = obj.optString("customBgColor", "").takeIf { it.isNotBlank() }
          ?.let { ThemeJsonSerializer.parseHexColor(it, 0xFF0A101AL) },
        customAccentColorArgb = obj.optString("customAccentColor", "").takeIf { it.isNotBlank() }
          ?.let { ThemeJsonSerializer.parseHexColor(it, 0xFF64D2FFL) },
        customFontId = obj.optString("customFontId", ""),
        animationTarget = anim
      )
    )
  }

  private fun groupToJson(group: ForegroundAppGroup): JSONObject = JSONObject().apply {
    put("id", group.id)
    put("name", group.name)
    put("enabled", group.enabled)
    val pkgArray = JSONArray()
    group.assignedPackages.sorted().forEach { pkgArray.put(it) }
    put("assignedPackages", pkgArray)
    put("profile", profileToJson(group.profile))
  }

  private fun groupFromJson(obj: JSONObject?, fallback: ForegroundAppGroup): ForegroundAppGroup {
    if (obj == null) return fallback
    val pkgs = LinkedHashSet<String>()
    val arr = obj.optJSONArray("assignedPackages")
    if (arr != null) {
      for (i in 0 until arr.length()) {
        val pkg = arr.optString(i, "").trim()
        if (pkg.isNotBlank()) pkgs.add(pkg)
      }
    }
    return ForegroundAppGroup.sanitize(
      ForegroundAppGroup(
        id = fallback.id,
        name = obj.optString("name", fallback.name),
        enabled = obj.optBoolean("enabled", fallback.enabled),
        assignedPackages = pkgs,
        profile = profileFromJson(obj.optJSONObject("profile"), fallback.profile)
      )
    )
  }

  fun toJson(cfg: CallExperienceStudioConfig): JSONObject = JSONObject().apply {
    val clean = CallExperienceStudioConfig.sanitize(cfg)
    put("foregroundDetectionEnabled", clean.foregroundDetectionEnabled)
    put("defaultProfile", profileToJson(clean.defaultProfile))
    put("group1", groupToJson(clean.group1))
    put("group2", groupToJson(clean.group2))
  }

  fun fromJson(
    obj: JSONObject?,
    legacyFallback: IncomingCallPresentationConfig
  ): CallExperienceStudioConfig {
    if (obj == null) return CallExperienceStudioConfig.fromLegacy(legacyFallback)
    val defConfig = CallExperienceStudioConfig.fromLegacy(legacyFallback)
    return CallExperienceStudioConfig.sanitize(
      CallExperienceStudioConfig(
        foregroundDetectionEnabled = obj.optBoolean("foregroundDetectionEnabled", false),
        defaultProfile = profileFromJson(obj.optJSONObject("defaultProfile"), defConfig.defaultProfile),
        group1 = groupFromJson(obj.optJSONObject("group1"), defConfig.group1),
        group2 = groupFromJson(obj.optJSONObject("group2"), defConfig.group2)
      )
    )
  }
}
