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
 * MERCHANTABILITY OR FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package org.thunderdog.challegram.ui;

import android.content.Context;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.IdRes;
import androidx.annotation.StringRes;

import com.catgram.x.meowx.MeowXPrivacyVaultManager;

import org.thunderdog.challegram.R;
import org.thunderdog.challegram.core.BiometricAuthentication;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.unsorted.Passcode;
import org.thunderdog.challegram.navigation.SettingsWrapBuilder;
import org.thunderdog.challegram.navigation.ViewController;
import org.thunderdog.challegram.telegram.Tdlib;
import org.thunderdog.challegram.telegram.TdlibAccount;
import org.thunderdog.challegram.telegram.TdlibManager;
import org.thunderdog.challegram.telegram.TdlibUi;
import org.thunderdog.challegram.navigation.ViewController.OptionColor;
import org.thunderdog.challegram.ui.SettingsAdapter;
import org.thunderdog.challegram.ui.ListItem;
import org.thunderdog.challegram.ui.ChatsController;
import org.thunderdog.challegram.util.StringList;
import org.thunderdog.challegram.tool.UI;
import org.thunderdog.challegram.v.CustomRecyclerView;

import me.vkryl.core.collection.IntList;

import java.util.ArrayList;
import java.util.List;

public class SettingsCatGramXPrivacyAndSecurityController extends RecyclerViewController<Void> implements View.OnClickListener, ViewController.SettingsIntDelegate {

    public SettingsCatGramXPrivacyAndSecurityController(Context context, Tdlib tdlib) {
        super(context, tdlib);
    }

    @Override
    public int getId() {
        return R.id.controller_catgramx_privacy_security;
    }

    @Override
    public CharSequence getName() {
        return Lang.getString(R.string.CatGramXPrivacyAndSecurity);
    }

    private SettingsAdapter adapter;
    private ListItem hiddenChatsItem;
    private ListItem hiddenAccountsItem;
    private ListItem autoHideItem;
    private ListItem archiveStealthItem;

    @Override
    protected void onCreateView(Context context, CustomRecyclerView recyclerView) {
        adapter = new SettingsAdapter(this) {
            @Override
            public void setValuedSetting(ListItem item, SettingView v, boolean isUpdate) {
                final int itemId = item.getId();
                MeowXPrivacyVaultManager vault = MeowXPrivacyVaultManager.getInstance();
                long accountId = tdlib.id();

                if (itemId == R.id.btn_vaultPasscode) {
                    v.setData(Passcode.instance().getModeName());
                } else if (itemId == R.id.btn_vaultBiometrics) {
                    v.getToggler().setRadioEnabled(vault.isBiometricsEnabled(accountId), isUpdate);
                } else if (itemId == R.id.btn_vaultTriggerMode) {
                    int mode = vault.getTriggerMode();
                    String modeStr;
                    if (mode == MeowXPrivacyVaultManager.TRIGGER_SEARCH) modeStr = Lang.getString(R.string.CatGramXTriggerSearch);
                    else if (mode == MeowXPrivacyVaultManager.TRIGGER_FAB) modeStr = Lang.getString(R.string.CatGramXTriggerCompose);
                    else modeStr = Lang.getString(R.string.CatGramXTriggerBoth);
                    v.setData(modeStr);
                } else if (itemId == R.id.btn_vaultAutoHide) {
                    v.getToggler().setRadioEnabled(vault.isAutoHideEnabled(), isUpdate);
                } else if (itemId == R.id.btn_hiddenChats) {
                    int count = vault.getHiddenChatsCount(accountId);
                    hiddenChatsItem.setData(count > 0 ? Lang.pluralBold(R.string.CatGramXHiddenChatsCount, count) : Lang.getString(R.string.CatGramXHiddenChatsEmpty));
                    v.setData(hiddenChatsItem.getData());
                } else if (itemId == R.id.btn_vaultNotificationMode) {
                    int mode = vault.getNotificationMode();
                    String modeStr = mode == MeowXPrivacyVaultManager.NOTIFICATION_MUTE ?
                        Lang.getString(R.string.CatGramXNotificationMute) :
                        Lang.getString(R.string.CatGramXNotificationDisguised);
                    v.setData(modeStr);
                } else if (itemId == R.id.btn_vaultLockArchive) {
                    v.getToggler().setRadioEnabled(vault.isArchiveLocked(), isUpdate);
                } else if (itemId == R.id.btn_vaultLockSecret) {
                    v.getToggler().setRadioEnabled(vault.isSecretChatsLocked(), isUpdate);
                } else if (itemId == R.id.btn_vaultLockSettings) {
                    v.getToggler().setRadioEnabled(vault.isSettingsLocked(), isUpdate);
                } else if (itemId == R.id.btn_hiddenAccounts) {
                    int count = vault.getHiddenAccountsCount();
                    hiddenAccountsItem.setData(count > 0 ? Lang.pluralBold(R.string.CatGramXHiddenAccountsCount, count) : Lang.getString(R.string.CatGramXHiddenAccountsEmpty));
                    v.setData(hiddenAccountsItem.getData());
                } else if (itemId == R.id.btn_vaultDecoyPasscode) {
                    v.setData(vault.isDecoyPasscodeEnabled(accountId) ? Lang.getString(R.string.CatGramXDecoyEnabled) : Lang.getString(R.string.CatGramXDecoyDisabled));
                } else if (itemId == R.id.btn_vaultArchiveStealth) {
                    v.getToggler().setRadioEnabled(vault.isArchiveStealthEnabled(), isUpdate);
                }
            }
        };

        final java.util.List<ListItem> items = new java.util.ArrayList<>();

        // Vault Passcode & Biometrics
        items.add(new ListItem(ListItem.TYPE_EMPTY_OFFSET_SMALL));
        items.add(new ListItem(ListItem.TYPE_HEADER, 0, 0, R.string.CatGramXVaultSecurity));
        items.add(new ListItem(ListItem.TYPE_SHADOW_TOP));
        items.add(new ListItem(ListItem.TYPE_VALUED_SETTING, R.id.btn_vaultPasscode, R.drawable.baseline_lock_24, R.string.CatGramXVaultPasscode));
        items.add(new ListItem(ListItem.TYPE_SEPARATOR_FULL));
        items.add(new ListItem(ListItem.TYPE_RADIO_SETTING, R.id.btn_vaultBiometrics, 0, R.string.CatGramXUnlockWithBiometrics));
        items.add(new ListItem(ListItem.TYPE_SHADOW_BOTTOM));

        // Reveal/Hide Trigger
        items.add(new ListItem(ListItem.TYPE_HEADER, 0, 0, R.string.CatGramXRevealTrigger));
        items.add(new ListItem(ListItem.TYPE_SHADOW_TOP));
        items.add(new ListItem(ListItem.TYPE_VALUED_SETTING, R.id.btn_vaultTriggerMode, R.drawable.baseline_search_24, R.string.CatGramXRevealTrigger));
        items.add(new ListItem(ListItem.TYPE_SHADOW_BOTTOM));

        // Trigger mode options (radio options dialog)
        items.add(new ListItem(ListItem.TYPE_DESCRIPTION, 0, 0, R.string.CatGramXTriggerModeInfo));

        // Auto-Hide Behavior
        items.add(new ListItem(ListItem.TYPE_HEADER, 0, 0, R.string.CatGramXAutoHide));
        items.add(new ListItem(ListItem.TYPE_SHADOW_TOP));
        autoHideItem = new ListItem(ListItem.TYPE_RADIO_SETTING, R.id.btn_vaultAutoHide, 0, R.string.CatGramXAutoHideOnBackground);
        items.add(autoHideItem);
        items.add(new ListItem(ListItem.TYPE_SHADOW_BOTTOM));
        items.add(new ListItem(ListItem.TYPE_DESCRIPTION, 0, 0, R.string.CatGramXAutoHideInfo));

        // Hidden Chats Management
        items.add(new ListItem(ListItem.TYPE_HEADER, 0, 0, R.string.CatGramXHiddenChats));
        items.add(new ListItem(ListItem.TYPE_SHADOW_TOP));
        hiddenChatsItem = new ListItem(ListItem.TYPE_VALUED_SETTING, R.id.btn_hiddenChats, R.drawable.baseline_eye_off_24, R.string.CatGramXHiddenChats);
        items.add(hiddenChatsItem);
        items.add(new ListItem(ListItem.TYPE_SHADOW_BOTTOM));

        // Notification Mode for Hidden Chats
        items.add(new ListItem(ListItem.TYPE_VALUED_SETTING, R.id.btn_vaultNotificationMode, R.drawable.baseline_notifications_off_24, R.string.CatGramXNotificationMode));
        items.add(new ListItem(ListItem.TYPE_SHADOW_BOTTOM));
        items.add(new ListItem(ListItem.TYPE_DESCRIPTION, 0, 0, R.string.CatGramXNotificationModeInfo));

        // Section & Folder Locks
        items.add(new ListItem(ListItem.TYPE_HEADER, 0, 0, R.string.CatGramXSectionLocks));
        items.add(new ListItem(ListItem.TYPE_SHADOW_TOP));
        items.add(new ListItem(ListItem.TYPE_RADIO_SETTING, R.id.btn_vaultLockArchive, 0, R.string.CatGramXLockArchivedChats));
        items.add(new ListItem(ListItem.TYPE_SEPARATOR_FULL));
        items.add(new ListItem(ListItem.TYPE_RADIO_SETTING, R.id.btn_vaultLockSecret, 0, R.string.CatGramXLockSecretChats));
        items.add(new ListItem(ListItem.TYPE_SEPARATOR_FULL));
        items.add(new ListItem(ListItem.TYPE_RADIO_SETTING, R.id.btn_vaultLockSettings, 0, R.string.CatGramXLockSettings));
        items.add(new ListItem(ListItem.TYPE_SHADOW_BOTTOM));

        // Hidden Accounts (Double Bottom)
        items.add(new ListItem(ListItem.TYPE_HEADER, 0, 0, R.string.CatGramXHiddenAccounts));
        items.add(new ListItem(ListItem.TYPE_SHADOW_TOP));
        hiddenAccountsItem = new ListItem(ListItem.TYPE_VALUED_SETTING, R.id.btn_hiddenAccounts, R.drawable.baseline_account_circle_24, R.string.CatGramXHiddenAccounts);
        items.add(hiddenAccountsItem);
        items.add(new ListItem(ListItem.TYPE_SHADOW_BOTTOM));

        items.add(new ListItem(ListItem.TYPE_VALUED_SETTING, R.id.btn_vaultDecoyPasscode, R.drawable.baseline_vpn_key_24, R.string.CatGramXDecoyPasscode));
        items.add(new ListItem(ListItem.TYPE_SHADOW_BOTTOM));
        items.add(new ListItem(ListItem.TYPE_DESCRIPTION, 0, 0, R.string.CatGramXDecoyPasscodeInfo));

        // Archive Stealth
        items.add(new ListItem(ListItem.TYPE_HEADER, 0, 0, R.string.CatGramXArchiveStealth));
        items.add(new ListItem(ListItem.TYPE_SHADOW_TOP));
        archiveStealthItem = new ListItem(ListItem.TYPE_RADIO_SETTING, R.id.btn_vaultArchiveStealth, 0, R.string.CatGramXHideArchivedChatsFolder);
        items.add(archiveStealthItem);
        items.add(new ListItem(ListItem.TYPE_SHADOW_BOTTOM));
        items.add(new ListItem(ListItem.TYPE_DESCRIPTION, 0, 0, R.string.CatGramXArchiveStealthInfo));

        // Backup & Restore
        items.add(new ListItem(ListItem.TYPE_HEADER, 0, 0, R.string.CatGramXBackupRestore));
        items.add(new ListItem(ListItem.TYPE_SHADOW_TOP));
        items.add(new ListItem(ListItem.TYPE_SETTING, R.id.btn_vaultExport, 0, R.string.CatGramXExportSettings));
        items.add(new ListItem(ListItem.TYPE_SEPARATOR_FULL));
        items.add(new ListItem(ListItem.TYPE_SETTING, R.id.btn_vaultImport, 0, R.string.CatGramXImportSettings));
        items.add(new ListItem(ListItem.TYPE_SHADOW_BOTTOM));

        adapter.setItems(items, false);
        recyclerView.setAdapter(adapter);
    }

    @Override
    public void onClick(View v) {
        final int id = v.getId();
        MeowXPrivacyVaultManager vault = MeowXPrivacyVaultManager.getInstance();
        long accountId = tdlib.id();

        if (id == R.id.btn_vaultPasscode) {
            // Open passcode setup for vault
            showPasscodeTypeOptions(false);
        } else if (id == R.id.btn_vaultBiometrics) {
            boolean enabled = adapter.toggleView(v);
            if (enabled) {
                if (!vault.hasVaultPasscode(accountId)) {
                    // Require passcode first
                    UI.showToast(R.string.CatGramXRequirePasscodeFirst, Toast.LENGTH_SHORT);
                    adapter.updateValuedSettingById(R.id.btn_vaultBiometrics);
                    return;
                }
                if (!BiometricAuthentication.isStrongAvailable(true)) {
                    UI.showToast(R.string.CatGramXBiometricsNotAvailable, Toast.LENGTH_SHORT);
                    adapter.updateValuedSettingById(R.id.btn_vaultBiometrics);
                    return;
                }
            }
            vault.setBiometricsEnabled(accountId, enabled);
        } else if (id == R.id.btn_vaultTriggerMode) {
            showTriggerModeOptions();
        } else if (id == R.id.btn_vaultAutoHide) {
            boolean enabled = adapter.toggleView(v);
            vault.setAutoHideEnabled(enabled);
        } else if (id == R.id.btn_hiddenChats) {
            // Navigate to Hidden Chats Management Controller
            navigateTo(new HiddenChatsManagementController(context(), tdlib));
        } else if (id == R.id.btn_vaultNotificationMode) {
            showNotificationModeOptions();
        } else if (id == R.id.btn_vaultLockArchive) {
            boolean enabled = adapter.toggleView(v);
            vault.setArchiveLocked(enabled);
        } else if (id == R.id.btn_vaultLockSecret) {
            boolean enabled = adapter.toggleView(v);
            vault.setSecretChatsLocked(enabled);
        } else if (id == R.id.btn_vaultLockSettings) {
            boolean enabled = adapter.toggleView(v);
            vault.setSettingsLocked(enabled);
        } else if (id == R.id.btn_hiddenAccounts) {
            // Navigate to Hidden Accounts Controller
            navigateTo(new HiddenAccountsController(context(), tdlib));
        } else if (id == R.id.btn_vaultDecoyPasscode) {
            showDecoyPasscodeSetup();
        } else if (id == R.id.btn_vaultArchiveStealth) {
            boolean enabled = adapter.toggleView(v);
            vault.setArchiveStealthEnabled(enabled);
            if (enabled) {
                // Refresh chat list to apply archive stealth
                ChatsController controller = ChatsController.current();
                if (controller != null) {
                    controller.refreshHiddenChats();
                }
            }
        } else if (id == R.id.btn_vaultExport) {
            vault.exportSettings(this);
        } else if (id == R.id.btn_vaultImport) {
            vault.importSettings(this, (success) -> {
                if (success) {
                    adapter.notifyDataSetChanged();
                    UI.showToast(R.string.CatGramXSettingsImported);
                }
            });
        }
    }

    private void showTriggerModeOptions() {
        MeowXPrivacyVaultManager vault = MeowXPrivacyVaultManager.getInstance();
        int currentMode = vault.getTriggerMode();

        showSettings(new SettingsWrapBuilder(R.id.btn_vaultTriggerMode)
            .setRawItems(new ListItem[] {
                new ListItem(ListItem.TYPE_RADIO_OPTION, R.id.btn_triggerSearch, 0, Lang.getString(R.string.CatGramXTriggerSearch), R.id.btn_vaultTriggerMode, currentMode == MeowXPrivacyVaultManager.TRIGGER_SEARCH),
                new ListItem(ListItem.TYPE_RADIO_OPTION, R.id.btn_triggerCompose, 0, Lang.getString(R.string.CatGramXTriggerCompose), R.id.btn_vaultTriggerMode, currentMode == MeowXPrivacyVaultManager.TRIGGER_FAB),
                new ListItem(ListItem.TYPE_RADIO_OPTION, R.id.btn_triggerBoth, 0, Lang.getString(R.string.CatGramXTriggerBoth), R.id.btn_vaultTriggerMode, currentMode == MeowXPrivacyVaultManager.TRIGGER_BOTH),
            })
            .setIntDelegate(this)
            .setAllowResize(false));
    }

    private void showNotificationModeOptions() {
        MeowXPrivacyVaultManager vault = MeowXPrivacyVaultManager.getInstance();
        int currentMode = vault.getNotificationMode();

        showSettings(new SettingsWrapBuilder(R.id.btn_vaultNotificationMode)
            .setRawItems(new ListItem[] {
                new ListItem(ListItem.TYPE_RADIO_OPTION, R.id.btn_notifMute, 0, Lang.getString(R.string.CatGramXNotificationMute), R.id.btn_vaultNotificationMode, currentMode == MeowXPrivacyVaultManager.NOTIFICATION_MUTE),
                new ListItem(ListItem.TYPE_RADIO_OPTION, R.id.btn_notifDisguised, 0, Lang.getString(R.string.CatGramXNotificationDisguised), R.id.btn_vaultNotificationMode, currentMode == MeowXPrivacyVaultManager.NOTIFICATION_DISGUISED),
            })
            .setIntDelegate(this)
            .setAllowResize(false));
    }

    private void showDecoyPasscodeSetup() {
        MeowXPrivacyVaultManager vault = MeowXPrivacyVaultManager.getInstance();
        long accountId = tdlib.id();

        if (vault.isDecoyPasscodeEnabled(accountId)) {
            // Show option to disable or change
            showOptions(Lang.getString(R.string.CatGramXDecoyPasscodeOptions), new int[] {
                R.id.btn_changeDecoy, R.id.btn_disableDecoy, R.id.btn_cancel
            }, new String[] {
                Lang.getString(R.string.CatGramXChangeDecoyPasscode),
                Lang.getString(R.string.CatGramXDisableDecoyPasscode),
                Lang.getString(R.string.Cancel)
            }, new int[] {
                OptionColor.NORMAL, OptionColor.RED, OptionColor.NORMAL
            }, new int[] {
                R.drawable.baseline_vpn_key_24, R.drawable.baseline_delete_24, R.drawable.baseline_cancel_24
            }, (itemView, resultId) -> {
                if (resultId == R.id.btn_changeDecoy) {
                    setupDecoyPasscode();
                } else if (resultId == R.id.btn_disableDecoy) {
                    vault.setDecoyPasscodeEnabled(accountId, false);
                    adapter.updateValuedSettingById(R.id.btn_vaultDecoyPasscode);
                }
                return true;
            });
        } else {
            setupDecoyPasscode();
        }
    }

    private void setupDecoyPasscode() {
        showPasscodeTypeOptions(true);
    }

    private void showPasscodeTypeOptions(boolean isDecoy) {
        boolean biometricsAvailable = BiometricAuthentication.isAvailable();
        int size = biometricsAvailable ? 5 : 4;
        IntList ids = new IntList(size);
        StringList strings = new StringList(size);
        IntList icons = new IntList(size);

        ids.append(R.id.btn_passcodeType_pin);
        strings.append(R.string.PasscodePIN);
        icons.append(R.drawable.vkryl_baseline_lock_pin_24);

        ids.append(R.id.btn_passcodeType_password);
        strings.append(R.string.login_Password);
        icons.append(R.drawable.mrgrigri_baseline_textbox_password_24);

        ids.append(R.id.btn_passcodeType_pattern);
        strings.append(R.string.PasscodePattern);
        icons.append(R.drawable.itsspelledhaley_baseline_lock_pattern_24);

        ids.append(R.id.btn_passcodeType_gesture);
        strings.append(R.string.PasscodeGesture);
        icons.append(R.drawable.baseline_gesture_24);

        if (biometricsAvailable) {
            ids.append(R.id.btn_passcodeType_biometrics);
            strings.append(BiometricAuthentication.ONLY_FINGERPRINT ? R.string.PasscodeFingerprint : R.string.PasscodeBiometrics);
            icons.append(R.drawable.baseline_fingerprint_24);
        }

        showOptions(Lang.getString(isDecoy ? R.string.CatGramXDecoyPasscodeType : R.string.CatGramXVaultPasscodeType), ids.get(), strings.get(), null, icons.get(), (itemView, id) -> {
            int mode;
            if (id == R.id.btn_passcodeType_pin) {
                mode = Passcode.MODE_PINCODE;
            } else if (id == R.id.btn_passcodeType_password) {
                mode = Passcode.MODE_PASSWORD;
            } else if (id == R.id.btn_passcodeType_pattern) {
                mode = Passcode.MODE_PATTERN;
            } else if (id == R.id.btn_passcodeType_gesture) {
                mode = Passcode.MODE_GESTURE;
            } else if (id == R.id.btn_passcodeType_biometrics) {
                mode = Passcode.MODE_BIOMETRICS;
            } else {
                mode = 0;
            }
            if (mode == 0) {
                return true;
            }
            if (mode == Passcode.MODE_BIOMETRICS && (!BiometricAuthentication.isAvailable() || BiometricAuthentication.isMissingEnrolledData(true))) {
                @StringRes int errorRes = BiometricAuthentication.ONLY_FINGERPRINT ? R.string.fingerprint_hint3 : R.string.biometrics_hint3;
                context().tooltipManager().builder(itemView).icon(R.drawable.baseline_error_24).show(tdlib, errorRes).hideDelayed();
                return true;
            }
            openPasscodeSetupForVault(mode, isDecoy);
            return true;
        });
    }

    private void openPasscodeSetupForVault(int mode, boolean isDecoy) {
        PasscodeController controller = new PasscodeController(context(), tdlib);
        controller.setPasscodeMode(PasscodeController.MODE_SETUP);
        controller.forceMode(mode);
        controller.setOnSetupComplete(passcode -> {
            MeowXPrivacyVaultManager vault = MeowXPrivacyVaultManager.getInstance();
            long accountId = tdlib.id();
            if (isDecoy) {
                vault.setDecoyPasscode(accountId, passcode);
                adapter.updateValuedSettingById(R.id.btn_vaultDecoyPasscode);
            } else {
                vault.setVaultPasscode(accountId, passcode);
                adapter.updateValuedSettingById(R.id.btn_vaultPasscode);
            }
        });
        navigateTo(controller);
    }

    @Override
    public void onApplySettings(@androidx.annotation.IdRes int id, android.util.SparseIntArray result) {
        if (id == R.id.btn_vaultTriggerMode) {
            if (result.size() == 1) {
                int resultId = result.valueAt(0);
                int mode;
                if (resultId == R.id.btn_triggerSearch) mode = MeowXPrivacyVaultManager.TRIGGER_SEARCH;
                else if (resultId == R.id.btn_triggerCompose) mode = MeowXPrivacyVaultManager.TRIGGER_FAB;
                else mode = MeowXPrivacyVaultManager.TRIGGER_BOTH;

                MeowXPrivacyVaultManager vault = MeowXPrivacyVaultManager.getInstance();
                vault.setTriggerMode(mode);
                adapter.updateValuedSettingById(R.id.btn_vaultTriggerMode);
            }
        } else if (id == R.id.btn_vaultNotificationMode) {
            if (result.size() == 1) {
                int resultId = result.valueAt(0);
                int mode = (resultId == R.id.btn_notifMute) ? MeowXPrivacyVaultManager.NOTIFICATION_MUTE : MeowXPrivacyVaultManager.NOTIFICATION_DISGUISED;

                MeowXPrivacyVaultManager vault = MeowXPrivacyVaultManager.getInstance();
                vault.setNotificationMode(mode);
                adapter.updateValuedSettingById(R.id.btn_vaultNotificationMode);
            }
        }
    }
}