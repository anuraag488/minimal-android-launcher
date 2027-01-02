package com.anu.launcher.service
import com.anu.launcher.core.runQuietly

import android.app.Notification
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color as AndroidColor
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Bundle
import android.os.PersistableBundle
import android.os.SystemClock
import android.service.notification.StatusBarNotification
import android.widget.RemoteViews
import android.widget.Toast
import androidx.compose.ui.graphics.asAndroidBitmap
import com.anu.launcher.core.LauncherLogger
import com.anu.launcher.data.toImageBitmap
import com.anu.launcher.data.NotificationSnoozeStore
import java.util.concurrent.ConcurrentHashMap
import com.anu.launcher.data.UserProfileRepository
import com.anu.launcher.model.AppProfileType

internal data class ActiveMediaSessionHandle(
    val token: MediaSession.Token,
    val controller: MediaController,
    val callback: MediaController.Callback
)

internal data class RuleActionFingerprint(
    val notificationKey: String,
    val postTime: Long,
    val title: String,
    val text: String,
    val ruleId: String = ""
)

internal data class ParsedNotificationRecord(
    val item: ActiveNotificationItem,
    val skipHistory: Boolean,
    val ruleMatch: Pair<String, String>?,
    val isGroupSummary: Boolean,
    val groupId: Pair<String, String>?,
    val visualsHydrated: Boolean = true
)

internal sealed interface SingleParseOutcome {
    data object Ignore : SingleParseOutcome
    data class Published(val record: ParsedNotificationRecord) : SingleParseOutcome
    data class RuleHandled(
        val historyItem: ActiveNotificationItem?,
        val ruleMatch: Pair<String, String>?
    ) : SingleParseOutcome
}

internal fun LauncherNotificationListenerService.parseSingleNotification(
    sbn: StatusBarNotification,
    hideOngoingForHistory: Boolean,
    includeVisuals: Boolean = true,
    evaluateRuleActions: Boolean = true
): SingleParseOutcome {
    return runCatching {
        val notification = sbn.notification ?: return SingleParseOutcome.Ignore
        val sbnUser = sbn.user
        val launcherApps = cachedLauncherApps
        val userManager = cachedUserManager
        val (profileType, _) = if (sbnUser != null) {
            UserProfileRepository.classifyProfile(launcherApps, sbnUser)
        } else {
            AppProfileType.PERSONAL to false
        }
        val userSerialNumber = if (profileType == AppProfileType.PERSONAL || sbnUser == null || userManager == null) {
            -1L
        } else {
            runCatching { userManager.getSerialNumberForUser(sbnUser) }.getOrDefault(-1L)
        }
        if (profileType == AppProfileType.PRIVATE && sbnUser != null && userManager != null) {
            val isPrivateLocked = runCatching { userManager.isQuietModeEnabled(sbnUser) }.getOrDefault(false)
            if (isPrivateLocked) return SingleParseOutcome.Ignore
        }
        val extras = notification.extras
        val isSummary = isGroupSummary(sbn)
        val pm = packageManager
        val density = resources.displayMetrics.density
        val iconPx = (24 * density).toInt().coerceAtLeast(24)
        val avatarPx = (28 * density).toInt().coerceAtLeast(28)
        val senderAvatarPx = (22 * density).toInt().coerceAtLeast(22)
        val actionIconPx = (18 * density).toInt().coerceAtLeast(18)
        val attachmentPreviewMaxPx = (180 * density).toInt().coerceIn(140, 360)

        val parsedConversation = extractMessagingConversation(
            sbnKey = sbn.key,
            sourcePackageName = sbn.packageName,
            extras = extras,
            senderAvatarPx = senderAvatarPx,
            attachmentPreviewMaxPx = attachmentPreviewMaxPx,
            includeVisuals = includeVisuals
        )
        val messages = parsedConversation.messages

        val (callInfo, callPersonIcon) = extractCallInfo(notification, extras)
        val extractedTitle = extractNotificationTitle(extras)
        val resolvedTitle = extractedTitle
            .ifEmpty { callInfo?.callerName.orEmpty() }
            .ifEmpty { parsedConversation.fallbackTitle }
        val text = if (messages.isNotEmpty()) {
            buildPlainFallbackFromMessages(messages, resolvedTitle)
        } else {
            extractCompleteNotificationText(extras)
        }

        val subText = extractNotificationSubText(extras, text)

        val isMedia = isMediaNotification(sbn)
        val progressInfo = if (!isMedia) extractNotificationProgress(extras, sbn.packageName, iconPx, includeVisuals) else null
        val chronometerInfo = if (!isMedia) extractChronometerInfo(notification, extras) else null

        @Suppress("DEPRECATION")
        val customContentView: RemoteViews? = notification.contentView
        @Suppress("DEPRECATION")
        val customBigContentView: RemoteViews? = notification.bigContentView ?: notification.headsUpContentView
        val hasCustomView = customContentView != null || customBigContentView != null

        // Never display an empty/stub group summary notification
        if (isSummary && !hasSubstantiveSummaryContent(extras, messages, isMedia, hasCustomView, progressInfo != null)) {
            return SingleParseOutcome.Ignore
        }

        val hasBigPictureExtra = extras != null && (
            extras.containsKey(Notification.EXTRA_PICTURE) ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && extras.containsKey(Notification.EXTRA_PICTURE_ICON))
            )
        if (
            resolvedTitle.isEmpty() &&
            text.isEmpty() &&
            messages.isEmpty() &&
            progressInfo == null &&
            !isMedia &&
            !hasCustomView &&
            !hasBigPictureExtra
        ) {
            return SingleParseOutcome.Ignore
        }

        val appName = getCachedAppLabel(sbn.packageName)
        val isOngoing = isOngoingNotification(sbn)
        val callHandledIntents = buildSet<PendingIntent> {
            callInfo?.answerIntent?.let { add(it) }
            callInfo?.declineIntent?.let { add(it) }
            callInfo?.hangUpIntent?.let { add(it) }
        }

        // Stage 1: Metadata, Rules & History run BEFORE any bitmap/icon decoding so
        // auto-dismissed/snoozed alerts and background notifications incur zero image cost.
        val activeRules = NotificationHub.rules
        val matchedRules = if (activeRules.isNotEmpty()) {
            NotificationRuleEngine.matchingRules(
                rules = activeRules,
                packageName = sbn.packageName,
                title = resolvedTitle.ifEmpty { appName },
                text = text,
                isOngoing = isOngoing,
                isMedia = isMedia,
                category = notification.category
            )
        } else {
            emptyList()
        }

        val (channelId, channelName) = resolveChannelInfo(sbn)
        val isDownloadProgress = isDownloadProgressNotification(
            packageName = sbn.packageName,
            title = resolvedTitle.ifEmpty { appName },
            text = text,
            subText = subText,
            channelId = channelId,
            channelName = channelName,
            category = notification.category,
            template = extras?.getString(Notification.EXTRA_TEMPLATE),
            hasProgress = progressInfo != null
        )
        var skipHistory = profileType == AppProfileType.PRIVATE || isDownloadProgress
        var ruleMatchSummary: Pair<String, String>? = null
        if (matchedRules.isNotEmpty()) {
            skipHistory = skipHistory || matchedRules.any { it.actionSkipHistory }
            ruleMatchSummary = summarizeRuleMatches(matchedRules)
        }
        if (evaluateRuleActions && matchedRules.isNotEmpty()) {
            val nowRuleMs = System.currentTimeMillis()
            val effectiveTitle = resolvedTitle.ifEmpty { appName }
            val baseFingerprint = RuleActionFingerprint(
                notificationKey = sbn.key,
                postTime = sbn.postTime,
                title = resolvedTitle,
                text = text
            )

            // 1. Auto-copy OTP (runs before snooze/dismiss so code is copied first; skip Private Space)
            if (profileType != AppProfileType.PRIVATE && matchedRules.any { it.actionAutoCopyOtp }) {
                if (processedOtpFingerprints.putIfAbsent(baseFingerprint, nowRuleMs) == null) {
                    pruneFingerprintMap(processedOtpFingerprints)
                    val code = NotificationRuleEngine.extractOtpCode(
                        title = resolvedTitle,
                        body = text,
                        allowBareDigitsFallback = false
                    )
                    if (!code.isNullOrBlank()) {
                        LauncherLogger.i(LauncherNotificationListenerService.TAG, "Rule action: autoCopyOtp pkg=${sbn.packageName}")
                        val appCtx = applicationContext
                        val codeCopy = code
                        mainHandler.post {
                            runQuietly {
                                val cm = appCtx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val clip = ClipData.newPlainText("OTP Code", codeCopy).apply {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        description.extras = PersistableBundle().apply {
                                            putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                                        }
                                    }
                                }
                                val clipboard = cm ?: return@runQuietly
                                clipboard.setPrimaryClip(clip)
                                Toast.makeText(appCtx, "Verification code copied", Toast.LENGTH_SHORT).show()
                                pendingOtpClearRunnable?.let { mainHandler.removeCallbacks(it) }
                                val clearRunnable = Runnable {
                                    pendingOtpClearRunnable = null
                                    runQuietly {
                                        val current = clipboard.primaryClip
                                        val currentText = if (current != null && current.itemCount > 0) {
                                            current.getItemAt(0)?.text?.toString()
                                        } else null
                                        if (currentText == codeCopy && current?.description?.label == "OTP Code") {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                                                clipboard.clearPrimaryClip()
                                            } else {
                                                clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
                                            }
                                        }
                                    }
                                }
                                pendingOtpClearRunnable = clearRunnable
                                mainHandler.postDelayed(clearRunnable, 60_000L)
                            }
                        }
                    }
                }
            }

            // 2. Auto-tap matching action button directly from raw notification.actions (no icon decoding)
            val rawActions = notification.actions
            if (profileType != AppProfileType.PRIVATE && !rawActions.isNullOrEmpty()) {
                for (autoTapRule in matchedRules) {
                    if (!autoTapRule.actionAutoTap || autoTapRule.autoTapActionQuery.isBlank()) continue
                    val query = autoTapRule.autoTapActionQuery.trim()
                    val targetPending = rawActions.firstNotNullOfOrNull { act ->
                        val pending = act.actionIntent ?: return@firstNotNullOfOrNull null
                        if (pending in callHandledIntents) return@firstNotNullOfOrNull null
                        if (!act.remoteInputs.isNullOrEmpty()) return@firstNotNullOfOrNull null
                        val actTitle = act.title?.toString()?.trim().orEmpty()
                        if (actTitle.contains(query, ignoreCase = true)) pending else null
                    } ?: continue
                    val tapKey = baseFingerprint.copy(ruleId = autoTapRule.id)
                    if (processedAutoTapFingerprints.putIfAbsent(tapKey, nowRuleMs) == null) {
                        pruneFingerprintMap(processedAutoTapFingerprints)
                        LauncherLogger.i(LauncherNotificationListenerService.TAG, "Rule action: autoTap rule='${autoTapRule.name}' pkg=${sbn.packageName}")
                        triggerActionPendingIntent(targetPending)
                    }
                    break
                }
            }

            // 3. Snooze (once per content fingerprint so re-posted notifications don't loop)
            val snoozeRule = matchedRules.firstOrNull { it.actionSnooze }
            if (snoozeRule != null && sbn.isClearable && !isOngoing) {
                val snoozeKey = baseFingerprint.copy(ruleId = snoozeRule.id)
                if (processedSnoozeFingerprints.putIfAbsent(snoozeKey, nowRuleMs) == null) {
                    pruneFingerprintMap(processedSnoozeFingerprints)
                    val durationMinutes = snoozeRule.snoozeDurationMinutes.coerceIn(5, 240)
                    val durationMs = durationMinutes * 60_000L
                    pendingCancelKeys[sbn.key] = nowRuleMs
                    val snoozedOk = runCatching { snoozeNotification(sbn.key, durationMs); true }.onFailure { err ->
                        pendingCancelKeys.remove(sbn.key)
                        LauncherLogger.e(LauncherNotificationListenerService.TAG, "Failed to snooze notification ${sbn.packageName}", err)
                    }.getOrDefault(false)
                    if (snoozedOk) {
                        LauncherLogger.i(LauncherNotificationListenerService.TAG, "Rule action: snooze rule='${snoozeRule.name}' mins=$durationMinutes pkg=${sbn.packageName}")
                        val appCtx = applicationContext
                        val keyCopy = sbn.key
                        val pkgCopy = sbn.packageName
                        if (profileType != AppProfileType.PRIVATE) {
                            mainHandler.post {
                                NotificationSnoozeStore.recordSnooze(
                                    key = keyCopy,
                                    packageName = pkgCopy,
                                    appName = appName,
                                    title = effectiveTitle,
                                    text = text,
                                    durationMinutes = durationMinutes,
                                    context = appCtx
                                )
                            }
                        }
                        val historyItem = if (!skipHistory) {
                            ActiveNotificationItem(
                                key = sbn.key,
                                packageName = sbn.packageName,
                                appName = appName,
                                title = effectiveTitle,
                                text = text,
                                postTime = sbn.postTime,
                                isClearable = sbn.isClearable,
                                isOngoing = isOngoing,
                                isMedia = isMedia,
                                appIcon = null,
                                contentIntent = notification.contentIntent,
                                actions = emptyList(),
                                channelId = channelId,
                                channelName = channelName,
                                userSerialNumber = userSerialNumber,
                                profileType = profileType
                            )
                        } else {
                            null
                        }
                        return SingleParseOutcome.RuleHandled(historyItem, ruleMatchSummary)
                    }
                }
            }

            // 4. Auto-dismiss (only clearable notifications can be cancelled by Android)
            if (sbn.isClearable && matchedRules.any { it.actionAutoDismiss }) {
                LauncherLogger.i(LauncherNotificationListenerService.TAG, "Rule action: autoDismiss pkg=${sbn.packageName}")
                pendingCancelKeys[sbn.key] = nowRuleMs
                runQuietly { cancelNotification(sbn.key) }
                val historyItem = if (!skipHistory && !(hideOngoingForHistory && isOngoing)) {
                    ActiveNotificationItem(
                        key = sbn.key,
                        packageName = sbn.packageName,
                        appName = appName,
                        title = effectiveTitle,
                        text = text,
                        postTime = sbn.postTime,
                        isClearable = sbn.isClearable,
                        isOngoing = isOngoing,
                        isMedia = isMedia,
                        appIcon = null,
                        contentIntent = notification.contentIntent,
                        actions = emptyList(),
                        channelId = channelId,
                        channelName = channelName,
                        userSerialNumber = userSerialNumber,
                        profileType = profileType
                    )
                } else {
                    null
                }
                return SingleParseOutcome.RuleHandled(historyItem, ruleMatchSummary)
            }
        }

        val ruleForceIncluded = matchedRules.any { it.actionIncludeInNotificationsWidget }
        val rulePinned = matchedRules.any { it.actionPinToTop }
        val ruleHighlightColor = matchedRules.firstOrNull { it.actionHighlight }?.highlightColorArgb

        // Stage 2: Rich visual hydration (icons, big pictures, avatars, action icons, colors)
        // runs ONLY when launcher UI or a temporary consumer is visible.
        val profileIconKey = if (profileType == AppProfileType.PERSONAL || userSerialNumber < 0L) {
            sbn.packageName
        } else {
            "${sbn.packageName}#u$userSerialNumber"
        }
        val appIcon = if (includeVisuals) {
            getCachedAppIcon(profileIconKey) {
                runCatching {
                    if (profileType != AppProfileType.PERSONAL && sbnUser != null) {
                        val activityIcon = launcherApps?.getActivityList(sbn.packageName, sbnUser)
                            ?.firstOrNull()
                            ?.getBadgedIcon(resources.displayMetrics.densityDpi)
                        (activityIcon ?: pm.getUserBadgedIcon(pm.getApplicationIcon(sbn.packageName), sbnUser))
                            .toImageBitmap(iconPx)
                    } else {
                        pm.getApplicationIcon(sbn.packageName).toImageBitmap(iconPx)
                    }
                }.getOrNull()
            }
        } else {
            null
        }

        val conversationAvatar = if (includeVisuals && messages.isNotEmpty()) {
            loadNotificationIconBitmap(notification.getLargeIcon(), sbn.packageName, avatarPx)
                ?: messages.lastOrNull { !it.isFromSelf && it.senderAvatar != null }?.senderAvatar
        } else {
            null
        }
        val bigPicture = if (includeVisuals && !isMedia && hasBigPictureExtra) {
            extractNotificationBigPicture(
                extras = extras,
                sourcePackageName = sbn.packageName,
                maxDimPx = (360f * density).toInt().coerceIn(480, 720)
            )
        } else {
            null
        }
        val hideLargeIconForBigPicture = bigPicture != null &&
            extras != null &&
            extras.containsKey(Notification.EXTRA_LARGE_ICON_BIG) &&
            @Suppress("DEPRECATION") (extras.get(Notification.EXTRA_LARGE_ICON_BIG) == null)
        val largeIconPx = (48 * density).toInt().coerceIn(48, 128)
        val largeIconBitmap = if (includeVisuals && messages.isEmpty() && !hideLargeIconForBigPicture) {
            loadNotificationIconBitmap(notification.getLargeIcon(), sbn.packageName, largeIconPx)
                ?: callPersonIcon?.let { loadNotificationIconBitmap(it, sbn.packageName, largeIconPx) }
        } else {
            null
        }
        val bigPictureDescription = if (bigPicture != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            extras?.getCharSequence(Notification.EXTRA_PICTURE_CONTENT_DESCRIPTION)
                ?.toString()?.trim()?.takeIf { it.isNotEmpty() }
        } else {
            null
        }

        val actions = if (includeVisuals) {
            notification.actions
                ?.mapNotNull { action ->
                    val pending = action.actionIntent ?: return@mapNotNull null
                    if (pending in callHandledIntents) return@mapNotNull null
                    val actionTitle = action.title?.toString()?.trim().orEmpty()
                    val actionIcon = loadNotificationIconBitmap(
                        icon = action.getIcon(),
                        sourcePackageName = sbn.packageName,
                        sizePx = actionIconPx
                    )

                    if (actionTitle.isEmpty() && actionIcon == null) {
                        return@mapNotNull null
                    }

                    val iconIsMonochrome = actionIcon?.let { bmp ->
                        runCatching { isActionBitmapMonochrome(bmp.asAndroidBitmap()) }.getOrDefault(true)
                    } ?: true

                    val remoteInputs = action.remoteInputs?.toList().orEmpty()
                    val primaryInput = remoteInputs.firstOrNull()
                    val placeholder = primaryInput?.label?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                    val choices = primaryInput?.choices
                        ?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotEmpty() } }
                        .orEmpty()

                    NotificationActionItem(
                        title = actionTitle,
                        actionIntent = pending,
                        icon = actionIcon,
                        isIconMonochrome = iconIsMonochrome,
                        remoteInputs = remoteInputs,
                        replyPlaceholder = placeholder,
                        replyChoices = choices
                    )
                }
                .orEmpty()
        } else {
            emptyList()
        }

        val mediaProgress = if (includeVisuals && isMedia) {
            extractMediaProgress(sbn.key, extras)
        } else {
            null
        }

        val rawNotifColor = notification.color
        val accentColorArgb: Int? = if (!includeVisuals) {
            null
        } else if (
            rawNotifColor != Notification.COLOR_DEFAULT &&
            AndroidColor.alpha(rawNotifColor) > 0
        ) {
            (0xFF000000.toInt() or (rawNotifColor and 0x00FFFFFF))
        } else {
            val mediaArtColor = if (isMedia) {
                runCatching {
                    (largeIconBitmap ?: loadNotificationIconBitmap(notification.getLargeIcon(), sbn.packageName, iconPx))
                        ?.asAndroidBitmap()
                        ?.let { extractDominantColorFromBitmap(it) }
                }.getOrNull()
            } else {
                null
            }
            mediaArtColor ?: getCachedIconColor(profileIconKey) {
                runCatching {
                    appIcon?.asAndroidBitmap()?.let { extractDominantColorFromBitmap(it) }
                }.getOrNull()
            }
        }

        val item = ActiveNotificationItem(
            key = sbn.key,
            packageName = sbn.packageName,
            appName = appName,
            subText = subText,
            title = resolvedTitle.ifEmpty { appName },
            text = text,
            postTime = sbn.postTime,
            isClearable = sbn.isClearable,
            isOngoing = isOngoing,
            isMedia = isMedia,
            category = notification.category,
            appIcon = appIcon,
            largeIcon = largeIconBitmap,
            contentIntent = notification.contentIntent,
            actions = actions,
            isGroupConversation = parsedConversation.isGroupConversation,
            conversationAvatar = conversationAvatar,
            bigPicture = bigPicture,
            bigPictureDescription = bigPictureDescription,
            messages = messages,
            chronometer = chronometerInfo,
            callInfo = callInfo,
            progress = progressInfo,
            mediaProgress = mediaProgress,
            accentColorArgb = accentColorArgb,
            isRulePinned = rulePinned,
            ruleHighlightColorArgb = ruleHighlightColor,
            isRuleForceIncluded = ruleForceIncluded,
            customContentView = customContentView,
            customBigContentView = customBigContentView,
            channelId = channelId,
            channelName = channelName,
            userSerialNumber = userSerialNumber,
            profileType = profileType
        )
        SingleParseOutcome.Published(
            ParsedNotificationRecord(
                item = item,
                skipHistory = skipHistory,
                ruleMatch = ruleMatchSummary,
                isGroupSummary = isSummary,
                groupId = groupIdOf(sbn),
                visualsHydrated = includeVisuals
            )
        )
    }.onFailure { err ->
        LauncherLogger.e(LauncherNotificationListenerService.TAG, "Failed to parse notification from ${sbn.packageName}", err)
    }.getOrDefault(SingleParseOutcome.Ignore)
}

internal fun LauncherNotificationListenerService.resolveChannelInfo(sbn: StatusBarNotification): Pair<String?, String?> {
    val channelId = runCatching {
        sbn.notification?.channelId?.takeIf { it.isNotBlank() }
    }.getOrNull()
    val channelName = runCatching {
        if (currentRanking?.getRanking(sbn.key, reusableRanking) == true) {
            reusableRanking.channel?.name?.toString()?.trim()?.takeIf { it.isNotBlank() }
        } else {
            null
        }
    }.getOrNull()
    return channelId to channelName
}

internal fun LauncherNotificationListenerService.extractMediaProgress(
    sbnKey: String,
    extras: Bundle?
): MediaProgressInfo? {
    val token = getMediaTokenFromBundle(extras)
    if (token != null) {
        val handle = ensureMediaSessionHandle(sbnKey, token)
        if (handle != null) {
            val duration = runCatching {
                handle.controller.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
            }.getOrDefault(0L).coerceAtLeast(0L)
            val pbState = runCatching { handle.controller.playbackState }.getOrNull()
            if (pbState != null) {
                val isPlaying = pbState.state == PlaybackState.STATE_PLAYING
                val hasDuration = duration > 0L && pbState.position >= 0L
                val speed = if (hasDuration && isPlaying) {
                    pbState.playbackSpeed.takeIf { it > 0f } ?: 1f
                } else {
                    0f
                }
                val updateTime = pbState.lastPositionUpdateTime
                    .takeIf { it > 0L } ?: SystemClock.elapsedRealtime()
                val canSeek = hasDuration && (pbState.actions and PlaybackState.ACTION_SEEK_TO) != 0L
                return MediaProgressInfo(
                    positionMs = if (hasDuration) pbState.position.coerceIn(0L, duration) else 0L,
                    durationMs = if (hasDuration) duration else 0L,
                    playbackSpeed = speed,
                    updateTimeElapsedMs = updateTime,
                    isPlaying = isPlaying,
                    canSeek = canSeek,
                    isTimeBased = hasDuration
                )
            }
        }
    }

    // Fallback for media notifications reporting progress via standard notification extras
    if (extras != null) {
        val indeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        val max = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val progress = extras.getInt(Notification.EXTRA_PROGRESS, -1)
        if (!indeterminate && max > 0 && progress in 0..max) {
            return MediaProgressInfo(
                positionMs = progress.toLong(),
                durationMs = max.toLong(),
                playbackSpeed = 0f,
                updateTimeElapsedMs = SystemClock.elapsedRealtime(),
                isPlaying = false,
                canSeek = false,
                isTimeBased = false
            )
        }
    }
    return null
}

private fun LauncherNotificationListenerService.ensureMediaSessionHandle(
    sbnKey: String,
    token: MediaSession.Token
): ActiveMediaSessionHandle? {
    val epochAtStart = connectionEpoch.get()
    if (isServiceDestroyed || NotificationHub.activeService !== this || !NotificationHub.shouldTrackMediaSessions) return null
    val existing = mediaSessions[sbnKey]
    if (existing != null && existing.token == token) {
        return existing
    }
    if (existing != null) {
        mediaSessions.remove(sbnKey, existing)
        runQuietly { existing.controller.unregisterCallback(existing.callback) }
    }
    return runCatching {
        val controller = MediaController(applicationContext, token)
        val callback = object : MediaController.Callback() {
            override fun onPlaybackStateChanged(state: PlaybackState?) {
                scheduleMediaKeyUpdate(sbnKey, 120L)
            }

            override fun onMetadataChanged(metadata: MediaMetadata?) {
                scheduleMediaKeyUpdate(sbnKey, 120L)
            }

            override fun onSessionDestroyed() {
                unregisterMediaSession(sbnKey)
                scheduleMediaKeyUpdate(sbnKey, 120L)
            }
        }
        controller.registerCallback(callback, mainHandler)
        val created = ActiveMediaSessionHandle(token, controller, callback)
        val previous = mediaSessions.put(sbnKey, created)
        if (previous != null && previous !== created) {
            runQuietly { previous.controller.unregisterCallback(previous.callback) }
        }
        if (
            isServiceDestroyed ||
            NotificationHub.activeService !== this ||
            !NotificationHub.shouldTrackMediaSessions ||
            connectionEpoch.get() != epochAtStart
        ) {
            if (mediaSessions.remove(sbnKey, created)) {
                runQuietly { controller.unregisterCallback(callback) }
            }
            return@runCatching null
        }
        created
    }.onFailure { err ->
        LauncherLogger.w(LauncherNotificationListenerService.TAG, "Failed to attach MediaController for $sbnKey", err)
    }.getOrNull()
}

internal fun pruneFingerprintMap(map: ConcurrentHashMap<RuleActionFingerprint, Long>) {
    if (map.size <= 200) return
    val cutoff = System.currentTimeMillis() - 6 * 60 * 60 * 1000L
    val it = map.entries.iterator()
    while (it.hasNext()) {
        if (it.next().value < cutoff) it.remove()
    }
    if (map.size > 200) {
        val toEvict = (map.size - 150).coerceAtLeast(1)
        map.entries
            .sortedBy { it.value }
            .take(toEvict)
            .forEach { entry -> map.remove(entry.key, entry.value) }
    }
}
