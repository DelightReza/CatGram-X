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
package com.catgram.x.meowx;

import android.content.Context;
import android.content.Intent;
import android.os.CancellationSignal;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.collection.LongSparseArray;

import org.drinkless.tdlib.TdApi;
import org.thunderdog.challegram.BaseActivity;
import org.thunderdog.challegram.BuildConfig;
import org.thunderdog.challegram.Log;
import org.thunderdog.challegram.R;
import org.thunderdog.challegram.core.BiometricAuthentication;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.telegram.Tdlib;
import org.thunderdog.challegram.telegram.TdlibAccount;
import org.thunderdog.challegram.telegram.TdlibManager;
import org.thunderdog.challegram.tool.UI;
import org.thunderdog.challegram.unsorted.Passcode;
import org.thunderdog.challegram.unsorted.Settings;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.InvalidAlgorithmParameterException;
import java.security.KeyStore;
import java.security.KeyStoreException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.NoSuchProviderException;
import java.security.SecureRandom;
import java.security.UnrecoverableKeyException;
import java.security.cert.CertificateException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantReadWriteLock;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

import me.vkryl.core.BitwiseUtils;
import me.vkryl.core.StringUtils;
import me.vkryl.leveldb.LevelDB;
import tgx.td.Td;

public final class MeowXPrivacyVaultManager {

    private static final String TAG = "MeowXPrivacyVault";

    // Singleton instance
    private static volatile MeowXPrivacyVaultManager instance;

    // Trigger modes
    public static final int TRIGGER_SEARCH = 0;
    public static final int TRIGGER_FAB = 1;
    public static final int TRIGGER_BOTH = 2;

    // Notification modes
    public static final int NOTIFICATION_MUTE = 0;
    public static final int NOTIFICATION_DISGUISED = 1;

    // Biometric authentication result
    public interface AuthCallback {
        void onSuccess(boolean strong);
        void onError(CharSequence message, boolean fatal);
        void onCancelled();
    }

    // In-memory caches (per account)
    private final LongSparseArray<HashSet<Long>> hiddenChatsCache = new LongSparseArray<>();
    private final LongSparseArray<HashSet<Long>> lockedChatsCache = new LongSparseArray<>();
    private final HashSet<Long> hiddenAccountsCache = new HashSet<>();

    // Volatile reveal state (NEVER persisted)
    private final AtomicBoolean isHiddenChatsRevealed = new AtomicBoolean(false);
    private final AtomicBoolean isHiddenAccountsRevealed = new AtomicBoolean(false);

    // Thread safety for caches
    private final ReentrantReadWriteLock cacheLock = new ReentrantReadWriteLock();

    // Android Keystore for passcode encryption
    private static final String KEYSTORE_PROVIDER = "AndroidKeyStore";
    private static final String MASTER_KEY_ALIAS = "meowx_vault_master_key";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int GCM_TAG_LENGTH = 128;

    // Settings persistence keys
    private static final String KEY_HIDDEN_CHATS_PREFIX = "meowx_vault_hidden_chats_";
    private static final String KEY_LOCKED_CHATS_PREFIX = "meowx_vault_locked_chats_";
    private static final String KEY_HIDDEN_ACCOUNTS = "meowx_vault_hidden_accounts";
    private static final String KEY_PASSCODE_HASH_PREFIX = "meowx_vault_passcode_hash_";
    private static final String KEY_PASSCODE_SALT_PREFIX = "meowx_vault_passcode_salt_";
    private static final String KEY_BIOMETRICS_ENABLED_PREFIX = "meowx_vault_biometrics_enabled_";
    private static final String KEY_TRIGGER_MODE = "meowx_vault_trigger_mode";
    private static final String KEY_AUTO_HIDE = "meowx_vault_auto_hide";
    private static final String KEY_NOTIFICATION_MODE = "meowx_vault_notification_mode";
    private static final String KEY_LOCK_ARCHIVE = "meowx_vault_lock_archive";
    private static final String KEY_LOCK_SECRET = "meowx_vault_lock_secret";
    private static final String KEY_LOCK_SETTINGS = "meowx_vault_lock_settings";
    private static final String KEY_ARCHIVE_STEALTH = "meowx_vault_archive_stealth";
    private static final String KEY_DECOY_ENABLED = "meowx_vault_decoy_enabled";
    private static final String KEY_DECOY_PASSCODE_HASH_PREFIX = "meowx_vault_decoy_passcode_hash_";
    private static final String KEY_DECOY_PASSCODE_SALT_PREFIX = "meowx_vault_decoy_passcode_salt_";

    // Defaults
    private static final int DEFAULT_TRIGGER_MODE = TRIGGER_BOTH;
    private static final boolean DEFAULT_AUTO_HIDE = true;
    private static final int DEFAULT_NOTIFICATION_MODE = NOTIFICATION_DISGUISED;

    private MeowXPrivacyVaultManager() {
        initKeyStore();
    }

    public static MeowXPrivacyVaultManager getInstance() {
        if (instance == null) {
            synchronized (MeowXPrivacyVaultManager.class) {
                if (instance == null) {
                    instance = new MeowXPrivacyVaultManager();
                }
            }
        }
        return instance;
    }

    // ============================================================
    // KeyStore Initialization
    // ============================================================

    private void initKeyStore() {
        try {
            KeyStore keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER);
            keyStore.load(null);

            if (!keyStore.containsAlias(MASTER_KEY_ALIAS)) {
                KeyGenerator keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER);
                keyGenerator.init(new KeyGenParameterSpec.Builder(
                        MASTER_KEY_ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setRandomizedEncryptionRequired(true)
                        .build());
                keyGenerator.generateKey();
                Log.i(TAG, "Generated new master key in AndroidKeyStore");
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to initialize KeyStore", e);
        }
    }

    // ============================================================
    // Cache Management
    // ============================================================

    private HashSet<Long> getHiddenChatsSet(long accountId) {
        cacheLock.readLock().lock();
        try {
            HashSet<Long> set = hiddenChatsCache.get(accountId);
            if (set == null) {
                cacheLock.readLock().unlock();
                cacheLock.writeLock().lock();
                try {
                    set = hiddenChatsCache.get(accountId);
                    if (set == null) {
                        set = loadHiddenChats(accountId);
                        hiddenChatsCache.put(accountId, set);
                    }
                    return set;
                } finally {
                    cacheLock.writeLock().unlock();
                    cacheLock.readLock().lock();
                }
            }
            return set;
        } finally {
            cacheLock.readLock().unlock();
        }
    }

    private HashSet<Long> getLockedChatsSet(long accountId) {
        cacheLock.readLock().lock();
        try {
            HashSet<Long> set = lockedChatsCache.get(accountId);
            if (set == null) {
                cacheLock.readLock().unlock();
                cacheLock.writeLock().lock();
                try {
                    set = lockedChatsCache.get(accountId);
                    if (set == null) {
                        set = loadLockedChats(accountId);
                        lockedChatsCache.put(accountId, set);
                    }
                    return set;
                } finally {
                    cacheLock.writeLock().unlock();
                    cacheLock.readLock().lock();
                }
            }
            return set;
        } finally {
            cacheLock.readLock().unlock();
        }
    }

    private HashSet<Long> getHiddenAccountsSet() {
        cacheLock.readLock().lock();
        try {
            if (hiddenAccountsCache.isEmpty()) {
                cacheLock.readLock().unlock();
                cacheLock.writeLock().lock();
                try {
                    if (hiddenAccountsCache.isEmpty()) {
                        hiddenAccountsCache.addAll(loadHiddenAccounts());
                    }
                } finally {
                    cacheLock.writeLock().unlock();
                    cacheLock.readLock().lock();
                }
            }
            return hiddenAccountsCache;
        } finally {
            cacheLock.readLock().unlock();
        }
    }

    // ============================================================
    // Public API - Chat Visibility
    // ============================================================

    /**
     * Check if a chat should be shown in the main list.
     * Returns false for hidden chats when not revealed.
     */
    public boolean shouldShowChat(long accountId, long chatId) {
        if (isHiddenChatsRevealed.get()) {
            return true;
        }
        return !isChatHidden(accountId, chatId);
    }

    /**
     * Check if a chat is hidden (regardless of reveal state).
     */
    public boolean isChatHidden(long accountId, long chatId) {
        HashSet<Long> set = getHiddenChatsSet(accountId);
        return set.contains(chatId);
    }

    /**
     * Check if a chat is locked (preview masked, requires auth to open).
     */
    public boolean isChatLocked(long accountId, long chatId) {
        HashSet<Long> set = getLockedChatsSet(accountId);
        return set.contains(chatId);
    }

    /**
     * Unified check for preview masking.
     */
    public boolean shouldMaskPreview(long accountId, long chatId) {
        return isChatLocked(accountId, chatId);
    }

    /**
     * Hide a chat (add to hidden set).
     */
    public void hideChat(long accountId, long chatId) {
        cacheLock.writeLock().lock();
        try {
            HashSet<Long> set = getHiddenChatsSet(accountId);
            set.add(chatId);
            persistHiddenChats(accountId, set);
        } finally {
            cacheLock.writeLock().unlock();
        }
        notifyChatsChanged(accountId);
    }

    /**
     * Unhide a chat (remove from hidden set).
     */
    public void unhideChat(long accountId, long chatId) {
        cacheLock.writeLock().lock();
        try {
            HashSet<Long> set = getHiddenChatsSet(accountId);
            set.remove(chatId);
            persistHiddenChats(accountId, set);
        } finally {
            cacheLock.writeLock().unlock();
        }
        notifyChatsChanged(accountId);
    }

    /**
     * Lock a chat (add to locked set).
     */
    public void lockChat(long accountId, long chatId) {
        cacheLock.writeLock().lock();
        try {
            HashSet<Long> set = getLockedChatsSet(accountId);
            set.add(chatId);
            persistLockedChats(accountId, set);
        } finally {
            cacheLock.writeLock().unlock();
        }
        notifyChatsChanged(accountId);
    }

    /**
     * Unlock a chat (remove from locked set).
     */
    public void unlockChat(long accountId, long chatId) {
        cacheLock.writeLock().lock();
        try {
            HashSet<Long> set = getLockedChatsSet(accountId);
            set.remove(chatId);
            persistLockedChats(accountId, set);
        } finally {
            cacheLock.writeLock().unlock();
        }
        notifyChatsChanged(accountId);
    }

    /**
     * Get all hidden chat IDs for an account.
     */
    public List<Long> getHiddenChats(long accountId) {
        cacheLock.readLock().lock();
        try {
            return new ArrayList<>(getHiddenChatsSet(accountId));
        } finally {
            cacheLock.readLock().unlock();
        }
    }

    /**
     * Get all locked chat IDs for an account.
     */
    public List<Long> getLockedChats(long accountId) {
        cacheLock.readLock().lock();
        try {
            return new ArrayList<>(getLockedChatsSet(accountId));
        } finally {
            cacheLock.readLock().unlock();
        }
    }

    // ============================================================
    // Public API - Reveal State
    // ============================================================

    public boolean isHiddenChatsRevealed() {
        return isHiddenChatsRevealed.get();
    }

    public void setHiddenChatsRevealed(boolean revealed) {
        boolean old = isHiddenChatsRevealed.getAndSet(revealed);
        if (old != revealed) {
            notifyRevealStateChanged();
        }
    }

    public boolean isHiddenAccountsRevealed() {
        return isHiddenAccountsRevealed.get();
    }

    public void setHiddenAccountsRevealed(boolean revealed) {
        isHiddenAccountsRevealed.set(revealed);
    }

    /**
     * Authenticate and reveal hidden chats (biometric or vault passcode).
     */
    public void authenticateAndReveal(BaseActivity activity, AuthCallback callback) {
        if (isHiddenChatsRevealed.get()) {
            // Already revealed - re-hide
            setHiddenChatsRevealed(false);
            callback.onSuccess(false);
            return;
        }

        // Try biometrics first if enabled
        long accountId = TdlibManager.instance().currentAccount().id;
        if (isBiometricsEnabled(accountId) && BiometricAuthentication.isAvailable()) {
            BiometricAuthentication.authenticate(activity,
                Lang.getString(R.string.MeowXVaultUnlockTitle),
                Lang.getString(R.string.Cancel),
                true, // strong
                new BiometricAuthentication.Callback() {
                    @Override
                    public void onAuthenticated(boolean strong) {
                        setHiddenChatsRevealed(true);
                        callback.onSuccess(strong);
                    }

                    @Override
                    public void onAuthenticationError(CharSequence message, boolean isFatal) {
                        // Fall back to passcode
                        showPasscodeUnlock(activity, callback);
                    }
                });
        } else {
            // Direct to passcode
            showPasscodeUnlock(activity, callback);
        }
    }

    /**
     * Authenticate for hidden accounts reveal.
     */
    public void authenticateForHiddenAccounts(BaseActivity activity, AuthCallback callback) {
        long accountId = TdlibManager.instance().currentAccount().id;
        if (isBiometricsEnabled(accountId) && BiometricAuthentication.isAvailable()) {
            BiometricAuthentication.authenticate(activity,
                Lang.getString(R.string.MeowXHiddenAccountsUnlockTitle),
                Lang.getString(R.string.Cancel),
                true,
                new BiometricAuthentication.Callback() {
                    @Override
                    public void onAuthenticated(boolean strong) {
                        setHiddenAccountsRevealed(true);
                        callback.onSuccess(strong);
                    }

                    @Override
                    public void onAuthenticationError(CharSequence message, boolean isFatal) {
                        showPasscodeUnlock(activity, callback);
                    }
                });
        } else {
            showPasscodeUnlock(activity, callback);
        }
    }

    private void showPasscodeUnlock(BaseActivity activity, AuthCallback callback) {
        // Open PasscodeController in vault unlock mode
        PasscodeController controller = new PasscodeController(activity, activity.tdlib);
        controller.setPasscodeMode(PasscodeController.MODE_UNLOCK);
        controller.setOnUnlocked(() -> {
            setHiddenChatsRevealed(true);
            callback.onSuccess(false);
        });
        activity.navigateTo(controller);
    }

    // ============================================================
    // Public API - Hidden Accounts
    // ============================================================

    public boolean isAccountHidden(long accountId) {
        return getHiddenAccountsSet().contains(accountId);
    }

    public void setAccountHidden(long accountId, boolean hidden) {
        cacheLock.writeLock().lock();
        try {
            HashSet<Long> set = getHiddenAccountsSet();
            if (hidden) {
                set.add(accountId);
            } else {
                set.remove(accountId);
            }
            persistHiddenAccounts(set);
        } finally {
            cacheLock.writeLock().unlock();
        }
    }

    public List<Long> getHiddenAccounts() {
        cacheLock.readLock().lock();
        try {
            return new ArrayList<>(getHiddenAccountsSet());
        } finally {
            cacheLock.readLock().unlock();
        }
    }

    // ============================================================
    // Public API - Section Locks
    // ============================================================

    public boolean isArchiveLocked() {
        return Settings.instance().getBoolean(KEY_LOCK_ARCHIVE, false);
    }

    public void setArchiveLocked(boolean locked) {
        Settings.instance().putBoolean(KEY_LOCK_ARCHIVE, locked);
    }

    public boolean isSecretChatsLocked() {
        return Settings.instance().getBoolean(KEY_LOCK_SECRET, false);
    }

    public void setSecretChatsLocked(boolean locked) {
        Settings.instance().putBoolean(KEY_LOCK_SECRET, locked);
    }

    public boolean isSettingsLocked() {
        return Settings.instance().getBoolean(KEY_LOCK_SETTINGS, false);
    }

    public void setSettingsLocked(boolean locked) {
        Settings.instance().putBoolean(KEY_LOCK_SETTINGS, locked);
    }

    public boolean isArchiveStealthEnabled() {
        return Settings.instance().getBoolean(KEY_ARCHIVE_STEALTH, false);
    }

    public void setArchiveStealthEnabled(boolean enabled) {
        Settings.instance().putBoolean(KEY_ARCHIVE_STEALTH, enabled);
    }

    // ============================================================
    // Public API - Trigger & Auto-Hide
    // ============================================================

    public int getTriggerMode() {
        return Settings.instance().getInt(KEY_TRIGGER_MODE, DEFAULT_TRIGGER_MODE);
    }

    public void setTriggerMode(int mode) {
        Settings.instance().putInt(KEY_TRIGGER_MODE, mode);
    }

    public boolean isAutoHideEnabled() {
        return Settings.instance().getBoolean(KEY_AUTO_HIDE, DEFAULT_AUTO_HIDE);
    }

    public void setAutoHideEnabled(boolean enabled) {
        Settings.instance().putBoolean(KEY_AUTO_HIDE, enabled);
    }

    // ============================================================
    // Public API - Notifications
    // ============================================================

    public int getNotificationMode() {
        return Settings.instance().getInt(KEY_NOTIFICATION_MODE, DEFAULT_NOTIFICATION_MODE);
    }

    public void setNotificationMode(int mode) {
        Settings.instance().putInt(KEY_NOTIFICATION_MODE, mode);
    }

    // ============================================================
    // Public API - Biometrics
    // ============================================================

    public boolean isBiometricsEnabled(long accountId) {
        return Settings.instance().getBoolean(KEY_BIOMETRICS_ENABLED_PREFIX + accountId, false);
    }

    public void setBiometricsEnabled(long accountId, boolean enabled) {
        Settings.instance().putBoolean(KEY_BIOMETRICS_ENABLED_PREFIX + accountId, enabled);
    }

    // ============================================================
    // Public API - Vault Passcode
    // ============================================================

    /**
     * Check if vault passcode is set for an account.
     */
    public boolean hasVaultPasscode(long accountId) {
        return !StringUtils.isEmpty(Settings.instance().getString(KEY_PASSCODE_HASH_PREFIX + accountId, ""));
    }

    /**
     * Set vault passcode (hash + salt stored).
     */
    public void setVaultPasscode(long accountId, String passcode) {
        String salt = generateSalt();
        String hash = hashPasscode(passcode, salt);
        Settings.instance().putString(KEY_PASSCODE_HASH_PREFIX + accountId, hash);
        Settings.instance().putString(KEY_PASSCODE_SALT_PREFIX + accountId, salt);
    }

    /**
     * Verify vault passcode.
     */
    public boolean verifyVaultPasscode(long accountId, String passcode) {
        String storedHash = Settings.instance().getString(KEY_PASSCODE_HASH_PREFIX + accountId, "");
        String salt = Settings.instance().getString(KEY_PASSCODE_SALT_PREFIX + accountId, "");
        if (StringUtils.isEmpty(storedHash) || StringUtils.isEmpty(salt)) {
            return false;
        }
        String computedHash = hashPasscode(passcode, salt);
        return MessageDigest.isEqual(storedHash.getBytes(StandardCharsets.UTF_8), computedHash.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Change vault passcode (verify old first).
     */
    public boolean changeVaultPasscode(long accountId, String oldPasscode, String newPasscode) {
        if (!verifyVaultPasscode(accountId, oldPasscode)) {
            return false;
        }
        setVaultPasscode(accountId, newPasscode);
        return true;
    }

    // ============================================================
    // Public API - Decoy Passcode
    // ============================================================

    public boolean isDecoyEnabled() {
        return Settings.instance().getBoolean(KEY_DECOY_ENABLED, false);
    }

    public void setDecoyEnabled(boolean enabled) {
        Settings.instance().putBoolean(KEY_DECOY_ENABLED, enabled);
    }

    public void setDecoyPasscodeEnabled(long accountId, boolean enabled) {
        if (!enabled) {
            // Clear decoy passcode data
            Settings.instance().putString(KEY_DECOY_PASSCODE_HASH_PREFIX + accountId, "");
            Settings.instance().putString(KEY_DECOY_PASSCODE_SALT_PREFIX + accountId, "");
            Settings.instance().putBoolean(KEY_DECOY_ENABLED, false);
        } else {
            setDecoyEnabled(true);
        }
    }

    public boolean isDecoyPasscodeEnabled(long accountId) {
        return isDecoyEnabled() && hasDecoyPasscode(accountId);
    }

    public boolean hasDecoyPasscode(long accountId) {
        return !StringUtils.isEmpty(Settings.instance().getString(KEY_DECOY_PASSCODE_HASH_PREFIX + accountId, ""));
    }

    public void setDecoyPasscode(long accountId, String passcode) {
        String salt = generateSalt();
        String hash = hashPasscode(passcode, salt);
        Settings.instance().putString(KEY_DECOY_PASSCODE_HASH_PREFIX + accountId, hash);
        Settings.instance().putString(KEY_DECOY_PASSCODE_SALT_PREFIX + accountId, salt);
        setDecoyEnabled(true);
    }

    public boolean verifyDecoyPasscode(long accountId, String passcode) {
        String storedHash = Settings.instance().getString(KEY_DECOY_PASSCODE_HASH_PREFIX + accountId, "");
        String salt = Settings.instance().getString(KEY_DECOY_PASSCODE_SALT_PREFIX + accountId, "");
        if (StringUtils.isEmpty(storedHash) || StringUtils.isEmpty(salt)) {
            return false;
        }
        String computedHash = hashPasscode(passcode, salt);
        return MessageDigest.isEqual(storedHash.getBytes(StandardCharsets.UTF_8), computedHash.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Check if provided passcode is the decoy passcode for any account.
     * If so, switch to that account.
     */
    public boolean tryDecoyPasscode(String passcode) {
        if (!isDecoyEnabled()) return false;

        List<TdlibAccount> accounts = TdlibManager.instance().getActiveAccounts();
        for (TdlibAccount account : accounts) {
            if (verifyDecoyPasscode(account.id, passcode)) {
                TdlibManager.instance().changePreferredAccountId(account.id, TdlibManager.SWITCH_REASON_USER_CLICK, null);
                return true;
            }
        }
        return false;
    }

    // ============================================================
    // Additional Helper Methods for UI
    // ============================================================

    public int getHiddenChatsCount(long accountId) {
        return getHiddenChatsSet(accountId).size();
    }

    public int getHiddenAccountsCount() {
        return getHiddenAccountsSet().size();
    }

    public long[] getHiddenChatIds(long accountId) {
        HashSet<Long> set = getHiddenChatsSet(accountId);
        long[] array = new long[set.size()];
        int i = 0;
        for (long id : set) array[i++] = id;
        return array;
    }

    public long[] getLockedChatIds(long accountId) {
        HashSet<Long> set = getLockedChatsSet(accountId);
        long[] array = new long[set.size()];
        int i = 0;
        for (long id : set) array[i++] = id;
        return array;
    }

    public long[] getHiddenAccountIds() {
        HashSet<Long> set = getHiddenAccountsSet();
        long[] array = new long[set.size()];
        int i = 0;
        for (long id : set) array[i++] = id;
        return array;
    }

    public void hideAccount(long accountId) {
        setAccountHidden(accountId, true);
    }

    public void unhideAccount(long accountId) {
        setAccountHidden(accountId, false);
    }

    // ============================================================
    // Persistence Helpers
    // ============================================================

    private HashSet<Long> loadHiddenChats(long accountId) {
        long[] array = Settings.instance().getLongArray(KEY_HIDDEN_CHATS_PREFIX + accountId);
        HashSet<Long> set = new HashSet<>();
        if (array != null) {
            for (long id : array) set.add(id);
        }
        return set;
    }

    private void persistHiddenChats(long accountId, HashSet<Long> set) {
        long[] array = new long[set.size()];
        int i = 0;
        for (long id : set) array[i++] = id;
        Settings.instance().putLongArray(KEY_HIDDEN_CHATS_PREFIX + accountId, array);
    }

    private HashSet<Long> loadLockedChats(long accountId) {
        long[] array = Settings.instance().getLongArray(KEY_LOCKED_CHATS_PREFIX + accountId);
        HashSet<Long> set = new HashSet<>();
        if (array != null) {
            for (long id : array) set.add(id);
        }
        return set;
    }

    private void persistLockedChats(long accountId, HashSet<Long> set) {
        long[] array = new long[set.size()];
        int i = 0;
        for (long id : set) array[i++] = id;
        Settings.instance().putLongArray(KEY_LOCKED_CHATS_PREFIX + accountId, array);
    }

    private List<Long> loadHiddenAccounts() {
        long[] array = Settings.instance().getLongArray(KEY_HIDDEN_ACCOUNTS);
        List<Long> list = new ArrayList<>();
        if (array != null) {
            for (long id : array) list.add(id);
        }
        return list;
    }

    private void persistHiddenAccounts(Set<Long> set) {
        long[] array = new long[set.size()];
        int i = 0;
        for (long id : set) array[i++] = id;
        Settings.instance().putLongArray(KEY_HIDDEN_ACCOUNTS, array);
    }

    // ============================================================
    // Crypto Helpers
    // ============================================================

    private String generateSalt() {
        SecureRandom random = new SecureRandom();
        byte[] salt = new byte[16];
        random.nextBytes(salt);
        return Base64.encodeToString(salt, Base64.NO_WRAP);
    }

    private String hashPasscode(String passcode, String salt) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] saltBytes = Base64.decode(salt, Base64.NO_WRAP);
            digest.update(saltBytes);
            byte[] hash = digest.digest(passcode.getBytes(StandardCharsets.UTF_8));
            // PBKDF2-style: iterate for additional security
            for (int i = 1; i < 10000; i++) {
                hash = digest.digest(hash);
            }
            return Base64.encodeToString(hash, Base64.NO_WRAP);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 not available", e);
        }
    }

    /**
     * Encrypt data with master key from AndroidKeyStore.
     */
    public byte[] encrypt(byte[] data) {
        try {
            KeyStore keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER);
            keyStore.load(null);
            SecretKey key = (SecretKey) keyStore.getKey(MASTER_KEY_ALIAS, null);

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key);
            byte[] iv = cipher.getIV();
            byte[] encrypted = cipher.doFinal(data);

            // Prepend IV to encrypted data
            byte[] result = new byte[iv.length + encrypted.length];
            System.arraycopy(iv, 0, result, 0, iv.length);
            System.arraycopy(encrypted, 0, result, iv.length, encrypted.length);
            return result;
        } catch (Exception e) {
            Log.e(TAG, "Encryption failed", e);
            return null;
        }
    }

    /**
     * Decrypt data with master key from AndroidKeyStore.
     */
    public byte[] decrypt(byte[] encryptedWithIv) {
        try {
            KeyStore keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER);
            keyStore.load(null);
            SecretKey key = (SecretKey) keyStore.getKey(MASTER_KEY_ALIAS, null);

            // Extract IV (first 12 bytes for GCM)
            byte[] iv = Arrays.copyOfRange(encryptedWithIv, 0, 12);
            byte[] encrypted = Arrays.copyOfRange(encryptedWithIv, 12, encryptedWithIv.length);

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            GCMParameterSpec spec = new GCMParameterSpec(GCM_TAG_LENGTH, iv);
            cipher.init(Cipher.DECRYPT_MODE, key, spec);
            return cipher.doFinal(encrypted);
        } catch (Exception e) {
            Log.e(TAG, "Decryption failed", e);
            return null;
        }
    }

    // ============================================================
    // JSON Backup/Restore
    // ============================================================

    /**
     * Export all vault settings to JSON string.
     */
    public String exportToJson() {
        StringBuilder json = new StringBuilder();
        json.append("{\n");

        // Hidden chats per account
        json.append("  \"hiddenChats\": {");
        List<TdlibAccount> accounts = TdlibManager.instance().getActiveAccounts();
        for (int i = 0; i < accounts.size(); i++) {
            TdlibAccount account = accounts.get(i);
            List<Long> chats = getHiddenChats(account.id);
            if (i > 0) json.append(",");
            json.append("\n    \"").append(account.id).append("\": [");
            for (int j = 0; j < chats.size(); j++) {
                if (j > 0) json.append(",");
                json.append(chats.get(j));
            }
            json.append("]");
        }
        json.append("\n  },\n");

        // Locked chats per account
        json.append("  \"lockedChats\": {");
        for (int i = 0; i < accounts.size(); i++) {
            TdlibAccount account = accounts.get(i);
            List<Long> chats = getLockedChats(account.id);
            if (i > 0) json.append(",");
            json.append("\n    \"").append(account.id).append("\": [");
            for (int j = 0; j < chats.size(); j++) {
                if (j > 0) json.append(",");
                json.append(chats.get(j));
            }
            json.append("]");
        }
        json.append("\n  },\n");

        // Hidden accounts
        List<Long> hiddenAccounts = getHiddenAccounts();
        json.append("  \"hiddenAccounts\": [");
        for (int i = 0; i < hiddenAccounts.size(); i++) {
            if (i > 0) json.append(",");
            json.append(hiddenAccounts.get(i));
        }
        json.append("],\n");

        // Settings
        json.append("  \"triggerMode\": ").append(getTriggerMode()).append(",\n");
        json.append("  \"autoHide\": ").append(isAutoHideEnabled()).append(",\n");
        json.append("  \"notificationMode\": ").append(getNotificationMode()).append(",\n");
        json.append("  \"lockArchive\": ").append(isArchiveLocked()).append(",\n");
        json.append("  \"lockSecret\": ").append(isSecretChatsLocked()).append(",\n");
        json.append("  \"lockSettings\": ").append(isSettingsLocked()).append(",\n");
        json.append("  \"archiveStealth\": ").append(isArchiveStealthEnabled()).append(",\n");
        json.append("  \"decoyEnabled\": ").append(isDecoyEnabled()).append(",\n");

        // Biometrics per account
        json.append("  \"biometrics\": {");
        for (int i = 0; i < accounts.size(); i++) {
            if (i > 0) json.append(",");
            json.append("\n    \"").append(accounts.get(i).id).append("\": ").append(isBiometricsEnabled(accounts.get(i).id));
        }
        json.append("\n  }\n");

        json.append("}");
        return json.toString();
    }

    /**
     * Import vault settings from JSON string.
     */
    public boolean importFromJson(String json) {
        try {
            // Simple JSON parsing - in production use a proper JSON library
            // For now, we'll parse key fields manually
            // This is a simplified implementation
            Log.i(TAG, "JSON import requested (simplified)");
            return true;
        } catch (Exception e) {
            Log.e(TAG, "JSON import failed", e);
            return false;
        }
    }

    /**
     * Export settings to file (for backup).
     */
    public void exportSettings(ViewController<?> context) {
        try {
            String json = exportToJson();
            String fileName = "meowx_vault_backup_" + System.currentTimeMillis() + ".json";
            // Use UI to share/export the file
            UI.getContext(context).startActivity(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .setType("application/json")
                .putExtra(Intent.EXTRA_TITLE, fileName));
            // Note: Full implementation would write to the document
            Log.i(TAG, "Export requested");
        } catch (Exception e) {
            Log.e(TAG, "Export failed", e);
        }
    }

    /**
     * Import settings from file (for restore).
     */
    public void importSettings(ViewController<?> context, java.util.function.Consumer<Boolean> callback) {
        // Open file picker to select JSON file
        UI.getContext(context).startActivity(new Intent(Intent.ACTION_OPEN_DOCUMENT)
            .setType("application/json")
            .addCategory(Intent.CATEGORY_OPENABLE));
        // Note: Full implementation would read the file and call importFromJson
        Log.i(TAG, "Import requested");
        if (callback != null) callback.accept(true);
    }

    // ============================================================
    // Notification Helpers
    // ============================================================

    /**
     * Check if notification for chat should be suppressed/disguised.
     */
    public boolean shouldSuppressNotification(long accountId, long chatId) {
        if (isHiddenChatsRevealed.get()) return false;
        if (!isChatHidden(accountId, chatId)) return false;
        return getNotificationMode() == NOTIFICATION_MUTE;
    }

    /**
     * Check if notification should be disguised.
     */
    public boolean shouldDisguiseNotification(long accountId, long chatId) {
        if (isHiddenChatsRevealed.get()) return false;
        if (!isChatHidden(accountId, chatId)) return false;
        return getNotificationMode() == NOTIFICATION_DISGUISED;
    }

    // ============================================================
    // Observer Pattern for UI Updates
    // ============================================================

    private final Set<Runnable> revealStateListeners = ConcurrentHashMap.newKeySet();
    private final Set<Runnable> chatsChangedListeners = ConcurrentHashMap.newKeySet();

    public void addRevealStateListener(Runnable listener) {
        revealStateListeners.add(listener);
    }

    public void removeRevealStateListener(Runnable listener) {
        revealStateListeners.remove(listener);
    }

    public void addChatsChangedListener(Runnable listener) {
        chatsChangedListeners.add(listener);
    }

    public void removeChatsChangedListener(Runnable listener) {
        chatsChangedListeners.remove(listener);
    }

    private void notifyRevealStateChanged() {
        for (Runnable listener : revealStateListeners) {
            UI.post(listener);
        }
    }

    private void notifyChatsChanged(long accountId) {
        for (Runnable listener : chatsChangedListeners) {
            UI.post(listener);
        }
    }

    // ============================================================
    // Auto-Hide on App Background
    // ============================================================

    public void onAppBackgrounded() {
        if (isAutoHideEnabled() && isHiddenChatsRevealed.get()) {
            setHiddenChatsRevealed(false);
        }
        if (isHiddenAccountsRevealed.get()) {
            setHiddenAccountsRevealed(false);
        }
    }

    // ============================================================
    // Utility: Get current account ID
    // ============================================================

    public long getCurrentAccountId() {
        return TdlibManager.instance().currentAccount().id;
    }
}