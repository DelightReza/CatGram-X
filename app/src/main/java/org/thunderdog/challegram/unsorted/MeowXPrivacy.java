/*
 * This file is a part of Telegram X
 * Copyright © 2014 (tgx-android@pm.me)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package org.thunderdog.challegram.unsorted;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import me.vkryl.core.StringUtils;
import me.vkryl.core.reference.ReferenceList;

/**
 * MeowX Privacy (CatGram X extension): protect individual chats behind a passcode.
 *
 * A protected chat is both removed from the chat list AND requires the MeowX
 * passcode to be opened. Hide and Lock are a single merged feature.
 *
 * State is kept in a dedicated SharedPreferences file so it is isolated from the
 * built-in app passcode and from TDLib chat clientData (which is server-synced).
 */
public class MeowXPrivacy {
  public static MeowXPrivacy instance () {
    if (instance == null) {
      instance = new MeowXPrivacy();
    }
    return instance;
  }

  private static MeowXPrivacy instance;

  private static final String PREFS_NAME = "meowx_privacy";
  private static final String KEY_ENABLED = "meowx_enabled";
  private static final String KEY_PASSCODE_HASH = "meowx_passcode_hash";
  private static final String KEY_HIDDEN_CHATS = "meowx_hidden_chats";
  private static final String KEY_SHOW_HIDDEN_CHATS = "meowx_show_hidden_chats";
  private static final String KEY_NOTIFICATIONS = "meowx_notifications";
  private static final String KEY_SHOW_HIDDEN_MESSAGE_NOTIFICATION = "meowx_show_hidden_message_notification";
  private static final String KEY_AUTO_HIDE_MODE = "meowx_auto_hide_mode";
  private static final String KEY_BIOMETRICS = "meowx_biometrics";
  public static final int AUTO_HIDE_OFF = 0;
  public static final int AUTO_HIDE_INSTANT_BACKGROUND = 1;
  public static final int AUTO_HIDE_AFTER_1_MIN = 2;
  public static final int AUTO_HIDE_AFTER_5_MIN = 3;
  public static final int AUTO_HIDE_AFTER_30_SEC = 4;
  public static final int AUTO_HIDE_AFTER_15_MIN = 5;
  public static final int AUTO_HIDE_AFTER_30_MIN = 6;
  public static final int AUTO_HIDE_NEVER = 7;

  public interface Listener {
    void onMeowXPrivacyChanged ();
  }

  private final SharedPreferences prefs;
  private final ReferenceList<Listener> listeners = new ReferenceList<>(true);
  private boolean enabled;
  private boolean showHiddenChats;
  private boolean notificationsEnabled;
  private boolean showHiddenMessageNotification;
  private int autoHideMode = AUTO_HIDE_OFF;
  private boolean biometricsEnabled;
  private long lastResumeTime = 0;
  private String passcodeHash;
  private final Set<Long> hiddenChats = new HashSet<>();

  // Unlock state for the current session: once the user enters the passcode,
  // locked chats can be opened until the process dies.
  private boolean sessionUnlocked;

  // Suppression depth for batching UI updates during rapid state changes
  // (e.g. unlock verify + setShowHiddenChats + setSessionUnlocked firing together).
  // While depth > 0, notifyChanged() is deferred until endSuppression() returns
  // depth to 0, at which point a single notification is sent.
  private int suppressionDepth = 0;
  private boolean pendingNotifyOnEndSuppression = false;

  // Auto-hide timer: locks hidden chats after the configured inactivity duration.
  private final Handler autoHideHandler = new Handler(Looper.getMainLooper());
  private Runnable autoHideLockRunnable;
  private long lastActivityTime = 0;

  private MeowXPrivacy () {
    prefs = AppContext.get().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    reload();
  }

  public void addListener (Listener listener) {
    listeners.add(listener);
  }

  public void removeListener (Listener listener) {
    listeners.remove(listener);
  }

  private void notifyChanged () {
    for (Listener listener : listeners) {
      listener.onMeowXPrivacyChanged();
    }
  }

  /** Call before a batch of state changes that each notify listeners. */
  public void beginSuppression () {
    suppressionDepth++;
  }

  /** Call after a batch; when depth returns to 0, sends one deferred notification. */
  public void endSuppression () {
    if (suppressionDepth > 0) {
      suppressionDepth--;
    }
    if (suppressionDepth == 0 && pendingNotifyOnEndSuppression) {
      pendingNotifyOnEndSuppression = false;
      notifyChangedIfNotSuppressed();
    }
  }

  /** Notify listeners, deferring to endSuppression() while suppression is active. */
  private void notifyChangedIfNotSuppressed () {
    if (suppressionDepth > 0) {
      pendingNotifyOnEndSuppression = true;
      return;
    }
    notifyChanged();
  }

  private synchronized void reload () {
    enabled = prefs.getBoolean(KEY_ENABLED, false);
    showHiddenChats = prefs.getBoolean(KEY_SHOW_HIDDEN_CHATS, false);
    notificationsEnabled = prefs.getBoolean(KEY_NOTIFICATIONS, true);
    showHiddenMessageNotification = prefs.getBoolean(KEY_SHOW_HIDDEN_MESSAGE_NOTIFICATION, false);
    autoHideMode = prefs.getInt(KEY_AUTO_HIDE_MODE, AUTO_HIDE_OFF);
    biometricsEnabled = prefs.getBoolean(KEY_BIOMETRICS, false);
    passcodeHash = prefs.getString(KEY_PASSCODE_HASH, null);
    hiddenChats.clear();
    String hidden = prefs.getString(KEY_HIDDEN_CHATS, null);
    if (!StringUtils.isEmpty(hidden)) {
      for (String part : hidden.split(",")) {
        if (!StringUtils.isEmpty(part)) {
          long id = StringUtils.parseLong(part);
          if (id != 0) {
            hiddenChats.add(id);
          }
        }
      }
    }
  }

  public boolean isEnabled () {
    return enabled;
  }

  public void setEnabled (boolean enabled) {
    if (this.enabled != enabled) {
      this.enabled = enabled;
      prefs.edit().putBoolean(KEY_ENABLED, enabled).apply();
      notifyChangedIfNotSuppressed();
    }
  }

  public boolean isShowHiddenChats () {
    return showHiddenChats;
  }

  public void setShowHiddenChats (boolean showHiddenChats) {
    if (this.showHiddenChats != showHiddenChats) {
      this.showHiddenChats = showHiddenChats;
      prefs.edit().putBoolean(KEY_SHOW_HIDDEN_CHATS, showHiddenChats).apply();
      notifyChangedIfNotSuppressed();
      if (showHiddenChats) {
        // User unveiled hidden chats — start the auto-hide inactivity timer.
        startAutoHideTimer();
      } else {
        cancelAutoHideTimer();
      }
    }
  }

  public boolean isNotificationsEnabled () {
    return notificationsEnabled;
  }

  public void setNotificationsEnabled (boolean notificationsEnabled) {
    if (this.notificationsEnabled != notificationsEnabled) {
      this.notificationsEnabled = notificationsEnabled;
      prefs.edit().putBoolean(KEY_NOTIFICATIONS, notificationsEnabled).apply();
      notifyChangedIfNotSuppressed();
    }
  }

  public boolean isShowHiddenMessageNotification () {
    return showHiddenMessageNotification;
  }

  public void setShowHiddenMessageNotification (boolean showHiddenMessageNotification) {
    if (this.showHiddenMessageNotification != showHiddenMessageNotification) {
      this.showHiddenMessageNotification = showHiddenMessageNotification;
      prefs.edit().putBoolean(KEY_SHOW_HIDDEN_MESSAGE_NOTIFICATION, showHiddenMessageNotification).apply();
      notifyChangedIfNotSuppressed();
    }
  }

  public int getAutoHideMode () {
    return autoHideMode;
  }

  public void setAutoHideMode (int autoHideMode) {
    if (this.autoHideMode != autoHideMode) {
      this.autoHideMode = autoHideMode;
      prefs.edit().putInt(KEY_AUTO_HIDE_MODE, autoHideMode).apply();
      notifyChangedIfNotSuppressed();
      // Cancel and restart the timer with the new duration.
      cancelAutoHideTimer();
      if (showHiddenChats) {
        startAutoHideTimer();
      }
    }
  }

  public boolean isBiometricsEnabled () {
    return biometricsEnabled;
  }

  public void setBiometricsEnabled (boolean biometricsEnabled) {
    if (this.biometricsEnabled != biometricsEnabled) {
      this.biometricsEnabled = biometricsEnabled;
      prefs.edit().putBoolean(KEY_BIOMETRICS, biometricsEnabled).apply();
      notifyChangedIfNotSuppressed();
    }
  }

  /**
   * Call when the app goes to the background. Records the pause time and
   * applies instant auto-hide if configured.
   */
  public void onAppPaused () {
    cancelAutoHideTimer();
    if (autoHideMode == AUTO_HIDE_INSTANT_BACKGROUND) {
      // Instantly lock the session and hide hidden chats when the app goes to background.
      // Batched under suppression so both state changes produce a single notification.
      beginSuppression();
      setSessionUnlocked(false);
      setShowHiddenChats(false);
      endSuppression();
    }
    lastResumeTime = System.currentTimeMillis();
  }

  /**
   * Call when the app comes to the foreground. If auto-hide is configured with
   * a time delay and that delay has elapsed since the app was paused, lock the
   * session so hidden chats require the passcode again.
   */
  public void onAppResumed () {
    long now = System.currentTimeMillis();
    if (lastResumeTime == 0) {
      lastResumeTime = now;
      return;
    }
    long elapsed = now - lastResumeTime;
    boolean shouldLock = false;
    if (autoHideMode == AUTO_HIDE_INSTANT_BACKGROUND) {
      // Already locked on pause; keep hidden chats hidden until passcode is entered
      shouldLock = true;
    } else if (autoHideDelayMillis() > 0 && elapsed >= autoHideDelayMillis()) {
      // Timed auto-hide: if the app was backgrounded long enough, lock now.
      shouldLock = true;
    }
    if (shouldLock) {
      // Lock session and hide hidden chats — batched under suppression for a single notification.
      beginSuppression();
      setSessionUnlocked(false);
      setShowHiddenChats(false);
      endSuppression();
    }
    lastResumeTime = now;
  }

  public boolean hasPasscode () {
    return !StringUtils.isEmpty(passcodeHash);
  }

  public boolean checkPasscode (String passcode) {
    if (StringUtils.isEmpty(passcode) || StringUtils.isEmpty(passcodeHash)) {
      return false;
    }
    return passcodeHash.equals(Passcode.getPasscodeHash(passcode));
  }

  public void setPasscode (String passcode) {
    passcodeHash = Passcode.getPasscodeHash(passcode);
    prefs.edit().putString(KEY_PASSCODE_HASH, passcodeHash).apply();
    notifyChangedIfNotSuppressed();
  }

  public void clearPasscode () {
    passcodeHash = null;
    prefs.edit().remove(KEY_PASSCODE_HASH).apply();
    notifyChangedIfNotSuppressed();
  }

  public boolean isChatHidden (long chatId) {
    return hiddenChats.contains(chatId);
  }

  public void setChatHidden (long chatId, boolean hidden) {
    if (hidden) {
      hiddenChats.add(chatId);
    } else {
      hiddenChats.remove(chatId);
    }
    prefs.edit().putString(KEY_HIDDEN_CHATS, join(hiddenChats)).apply();
    notifyChangedIfNotSuppressed();
  }

  public List<Long> getHiddenChats () {
    return new ArrayList<>(hiddenChats);
  }

  private static String join (Set<Long> ids) {
    StringBuilder b = new StringBuilder();
    boolean first = true;
    for (long id : ids) {
      if (!first) {
        b.append(',');
      }
      b.append(id);
      first = false;
    }
    return b.toString();
  }

  public boolean isSessionUnlocked () {
    return sessionUnlocked;
  }

  public void setSessionUnlocked (boolean unlocked) {
    if (this.sessionUnlocked == unlocked) {
      return; // No state change — skip notification to avoid spurious reloads
    }
    sessionUnlocked = unlocked;
    notifyChangedIfNotSuppressed();
    if (unlocked) {
      // Session just unlocked — (re)start the auto-hide inactivity timer.
      startAutoHideTimer();
    } else {
      cancelAutoHideTimer();
    }
  }

  /**
   * Call on any user interaction so the auto-hide inactivity timer resets.
   */
  public void onUserActivity () {
    lastActivityTime = System.currentTimeMillis();
    resetAutoHideTimer();
  }

  private long autoHideDelayMillis () {
    switch (autoHideMode) {
      case AUTO_HIDE_AFTER_30_SEC: return 30_000L;
      case AUTO_HIDE_AFTER_1_MIN:  return 60_000L;
      case AUTO_HIDE_AFTER_5_MIN:  return 300_000L;
      case AUTO_HIDE_AFTER_15_MIN: return 900_000L;
      case AUTO_HIDE_AFTER_30_MIN: return 1_800_000L;
      default:                     return 0L; // OFF, INSTANT_BACKGROUND, NEVER -> no timed lock
    }
  }

  private void startAutoHideTimer () {
    cancelAutoHideTimer();
    long delay = autoHideDelayMillis();
    if (delay > 0 && showHiddenChats && sessionUnlocked) {
      autoHideLockRunnable = () -> {
        beginSuppression();
        setSessionUnlocked(false);
        setShowHiddenChats(false);
        endSuppression();
      };
      autoHideHandler.postDelayed(autoHideLockRunnable, delay);
    }
  }

  private void cancelAutoHideTimer () {
    if (autoHideLockRunnable != null) {
      autoHideHandler.removeCallbacks(autoHideLockRunnable);
      autoHideLockRunnable = null;
    }
  }

  private void resetAutoHideTimer () {
    if (showHiddenChats && sessionUnlocked && autoHideDelayMillis() > 0) {
      startAutoHideTimer();
    }
  }
}
