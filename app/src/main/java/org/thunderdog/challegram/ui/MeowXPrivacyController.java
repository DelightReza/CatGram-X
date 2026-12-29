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
package org.thunderdog.challegram.ui;

import android.content.Context;
import android.content.DialogInterface;
import android.view.View;

import org.thunderdog.challegram.R;
import org.thunderdog.challegram.core.BiometricAuthentication;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.tool.UI;
import org.thunderdog.challegram.component.base.SettingView;
import org.thunderdog.challegram.component.base.TogglerView;
import org.drinkless.tdlib.TdApi;
import org.thunderdog.challegram.telegram.Tdlib;
import org.thunderdog.challegram.theme.Theme;
import org.thunderdog.challegram.unsorted.MeowXPrivacy;
import org.thunderdog.challegram.widget.CheckBoxView;
import org.thunderdog.challegram.v.CustomRecyclerView;

/**
 * MeowX Privacy settings: enable the feature, set a passcode, and pick which
 * chats are hidden from the chat list or locked behind the passcode.
 */
public class MeowXPrivacyController extends RecyclerViewController<Void> implements View.OnClickListener {
  public MeowXPrivacyController (Context context, Tdlib tdlib) {
    super(context, tdlib);
  }

  @Override
  public int getId () {
    return R.id.controller_meowx_privacy;
  }

  @Override
  public CharSequence getName () {
    return Lang.getString(R.string.MeowXPrivacyAndSecurity);
  }

  private SettingsAdapter adapter;
  private boolean passcodeGateShown;

  @Override
  public void onFocus () {
    super.onFocus();
    // When the settings screen is revealed again (e.g. after passcode overlay
    // dismisses), reset the gate flag so the passcode is required again.
    passcodeGateShown = false;
  }

  @Override
  public void onPrepareToShow () {
    super.onPrepareToShow();
    MeowXPrivacy privacy = MeowXPrivacy.instance();
    if (!privacy.isEnabled()) {
      return;
    }
    // Gate opening behind passcode if set.
    // Defer with UI.post() because NavigationController.navigateTo() rejects
    // nested navigation while the current navigation is still animating.
    // Skip the gate if the session is already unlocked (user entered passcode
    // earlier in this session); the gate only re-triggers when the session
    // is re-locked (e.g. auto-hide instant background locks on pause).
    if (privacy.hasPasscode() && !passcodeGateShown && !privacy.isSessionUnlocked()) {
      passcodeGateShown = true;
      UI.post(() -> {
        MeowXPasscodeController c = new MeowXPasscodeController(context(), tdlib);
        MeowXPasscodeController.Args args = new MeowXPasscodeController.Args();
        args.mode = MeowXPasscodeController.MODE_UNLOCK;
        args.biometricsEnabled = privacy.isBiometricsEnabled();
        args.onUnlocked = new Runnable() {
          @Override
          public void run () {
            privacy.setSessionUnlocked(true);
            passcodeGateShown = false;
          }
        };
        c.setArguments(args);
        if (!navigateTo(c)) {
          // Navigation failed (still animating); retry after animation settles.
          UI.post(() -> navigateTo(c), 350L);
        }
      }, 350L);
    } else if (!privacy.hasPasscode() && !passcodeGateShown) {
      // No passcode set yet — ask user to create one
      passcodeGateShown = true;
      UI.post(this::askNewPasscode, 350L);
    }
  }

  @Override
  public void onCleanAfterHide () {
    super.onCleanAfterHide();
    passcodeGateShown = false;
  }

  @Override
  protected void onCreateView (Context context, CustomRecyclerView recyclerView) {
    adapter = new SettingsAdapter(this) {
      @Override
      protected void setValuedSetting (ListItem item, SettingView view, boolean isUpdate) {
        if (item.getViewType() == ListItem.TYPE_VALUED_SETTING_COMPACT_WITH_TOGGLER) {
          TogglerView toggler = view.getToggler();
          if (toggler != null) {
            toggler.setRadioEnabled(item.isSelected(), false);
          }
        }
      }
    };
    MeowXPrivacy.instance().addListener(listener);
    rebuildItems();
    recyclerView.setAdapter(adapter);
  }

  private void rebuildItems () {
    MeowXPrivacy privacy = MeowXPrivacy.instance();
    boolean enabled = privacy.isEnabled();
    boolean showHidden = privacy.isShowHiddenChats();
    boolean hasPasscode = privacy.hasPasscode();
    boolean notificationsEnabled = privacy.isNotificationsEnabled();

    java.util.List<ListItem> items = new java.util.ArrayList<>();
    items.add(new ListItem(ListItem.TYPE_SHADOW_TOP));
    items.add(new ListItem(ListItem.TYPE_HEADER, 0, 0, R.string.CatGramXPrivacyTitle));
    items.add(new ListItem(ListItem.TYPE_DESCRIPTION, 0, 0, R.string.CatGramXPrivacySummary));
    items.add(new ListItem(ListItem.TYPE_SEPARATOR));
    // Master enable toggle — always visible.
    items.add(new ListItem(ListItem.TYPE_VALUED_SETTING_COMPACT_WITH_TOGGLER, R.id.btn_meowx_enable, R.drawable.baseline_lock_24, R.string.MeowXPrivacyEnable).setSelected(enabled));
    items.add(new ListItem(ListItem.TYPE_DESCRIPTION, 0, 0, R.string.MeowXPrivacyEnableInfo));
    items.add(new ListItem(ListItem.TYPE_SEPARATOR));

    if (enabled) {
      // Show Hidden Chats — only visible when master is ON.
      items.add(new ListItem(ListItem.TYPE_VALUED_SETTING_COMPACT_WITH_TOGGLER, R.id.btn_meowx_show_hidden, R.drawable.baseline_visibility_24, R.string.MeowXPrivacyShowHiddenChats).setSelected(showHidden));
      items.add(new ListItem(ListItem.TYPE_DESCRIPTION, 0, 0, R.string.MeowXPrivacyShowHiddenChatsInfo));
      items.add(new ListItem(ListItem.TYPE_SEPARATOR));

      // Notifications — only visible when master is ON.
      // The setting is "Disable Notification": toggle ON means notifications disabled.
      items.add(new ListItem(ListItem.TYPE_VALUED_SETTING_COMPACT_WITH_TOGGLER, R.id.btn_meowx_notifications, R.drawable.baseline_notifications_off_24, R.string.MeowXPrivacyNotifications).setSelected(!notificationsEnabled));
      items.add(new ListItem(ListItem.TYPE_DESCRIPTION, 0, 0, R.string.MeowXPrivacyNotificationsInfo));

      // Show Hidden Message Notifications — only visible when master ON + notifications enabled.
      // The setting is "Hide Hidden Message Notification": toggle ON means hidden message
      // notifications are hidden (suppressed content, generic "You have a new message" instead).
      if (notificationsEnabled) {
        items.add(new ListItem(ListItem.TYPE_VALUED_SETTING_COMPACT_WITH_TOGGLER, R.id.btn_meowx_show_hidden_message_notification, R.drawable.baseline_notifications_off_24, R.string.MeowXPrivacyShowHiddenMessageNotification).setSelected(privacy.isShowHiddenMessageNotification()));
        items.add(new ListItem(ListItem.TYPE_DESCRIPTION, 0, 0, R.string.MeowXPrivacyShowHiddenMessageNotificationInfo));
        items.add(new ListItem(ListItem.TYPE_SEPARATOR));
      }

      // Passcode — only visible when master is ON.
      items.add(hasPasscode ?
        new ListItem(ListItem.TYPE_SETTING, R.id.btn_meowx_change_passcode, R.drawable.baseline_lock_24, R.string.MeowXPrivacyChangePasscode) :
        new ListItem(ListItem.TYPE_SETTING, R.id.btn_meowx_set_passcode, R.drawable.baseline_lock_24, R.string.MeowXPrivacySetPasscode));
      items.add(new ListItem(ListItem.TYPE_DESCRIPTION, 0, 0, R.string.MeowXPrivacyPasscodeInfo));

      // Biometrics — only visible when master is ON and biometric sensor available.
      if (BiometricAuthentication.isAvailable()) {
        items.add(new ListItem(ListItem.TYPE_VALUED_SETTING_COMPACT_WITH_TOGGLER, R.id.btn_meowx_biometrics, R.drawable.baseline_fingerprint_24, R.string.MeowXPrivacyBiometrics).setSelected(privacy.isBiometricsEnabled()));
        items.add(new ListItem(ListItem.TYPE_DESCRIPTION, 0, 0, R.string.MeowXPrivacyBiometricsInfo));
        items.add(new ListItem(ListItem.TYPE_SEPARATOR));
      }

      // Auto Hide — only visible when master is ON.
      items.add(new ListItem(ListItem.TYPE_SETTING, R.id.btn_meowx_auto_hide, 0, R.string.MeowXPrivacyAutoHide));
      items.add(new ListItem(ListItem.TYPE_DESCRIPTION, 0, 0, R.string.MeowXPrivacyAutoHideInfo));
      items.add(new ListItem(ListItem.TYPE_SEPARATOR));

      // Hide Chats — only visible when master is ON.
      items.add(new ListItem(ListItem.TYPE_SETTING, R.id.btn_meowx_hide_chats, 0, R.string.MeowXPrivacyHideChats));
      items.add(new ListItem(ListItem.TYPE_DESCRIPTION, 0, 0, R.string.MeowXPrivacyHideChatsInfo));
    }

    items.add(new ListItem(ListItem.TYPE_SHADOW_BOTTOM));
    adapter.setItems(items.toArray(new ListItem[0]), false);
  }

  private final MeowXPrivacy.Listener listener = new MeowXPrivacy.Listener() {
    @Override
    public void onMeowXPrivacyChanged () {
      rebuildItems();
    }
  };

  @Override
  public void onClick (View v) {
    int id = v.getId();
    if (id == R.id.btn_meowx_enable) {
      ListItem item = (ListItem) v.getTag();
      if (item == null) {
        return;
      }
      TogglerView toggler = ((SettingView) v).getToggler();
      if (toggler != null) {
        boolean now = toggler.toggle(true);
        item.setSelected(now);
        MeowXPrivacy privacy = MeowXPrivacy.instance();
        if (now) {
          // Enabling: require a MeowX passcode to be set first.
          if (!privacy.hasPasscode()) {
            // No passcode yet — prompt the user to set one (Set PIN → Confirm PIN).
            MeowXPasscodeController c = new MeowXPasscodeController(context(), tdlib);
            MeowXPasscodeController.Args args = new MeowXPasscodeController.Args();
            args.mode = MeowXPasscodeController.MODE_SETUP;
            args.titleRes = R.string.MeowXPrivacySetNewPIN;
            args.onPasscodeSet = new MeowXPasscodeController.StringCallback() {
              @Override
              public void onString(String pin) {
                privacy.beginSuppression();
                privacy.setPasscode(pin);
                privacy.setEnabled(true);
                privacy.endSuppression();
                rebuildItems();
              }
            };
            c.setArguments(args);
            UI.post(() -> {
              if (!navigateTo(c)) {
                UI.post(() -> navigateTo(c), 350L);
              }
            }, 350L);
            return;
          }
          // Passcode already set — just turn it on.
          privacy.setEnabled(true);
          rebuildItems();
        } else {
          // Disabling: require MeowX passcode first (if a passcode is set).
          if (!privacy.hasPasscode()) {
            privacy.beginSuppression();
            privacy.setEnabled(false);
            privacy.clearPasscode();
            privacy.endSuppression();
            rebuildItems();
            return;
          }
          MeowXPasscodeController c = new MeowXPasscodeController(context(), tdlib);
          MeowXPasscodeController.Args args = new MeowXPasscodeController.Args();
          args.mode = MeowXPasscodeController.MODE_UNLOCK;
          args.biometricsEnabled = privacy.isBiometricsEnabled();
          args.unlockTitleRes = R.string.MeowXPrivacyPasscodeRequiredToDisable;
          args.onUnlocked = new Runnable() {
            @Override
            public void run () {
              privacy.beginSuppression();
              privacy.setEnabled(false);
              privacy.clearPasscode();
              privacy.endSuppression();
              rebuildItems();
            }
          };
          c.setArguments(args);
          UI.post(() -> {
            if (!navigateTo(c)) {
              UI.post(() -> navigateTo(c), 350L);
            }
          }, 350L);
        }
        return;
      }
    }
    if (id == R.id.btn_meowx_show_hidden) {
      TogglerView toggler = ((SettingView) v).getToggler();
      if (toggler != null) {
        boolean now = toggler.toggle(true);
        ListItem showItem = (ListItem) v.getTag();
        if (showItem != null) {
          showItem.setSelected(now);
        }
        MeowXPrivacy privacy = MeowXPrivacy.instance();
        if (now && !privacy.isSessionUnlocked()) {
          // Unveiling requires passcode
          if (!privacy.hasPasscode()) {
            toggler.toggle(false);
            if (showItem != null) {
              showItem.setSelected(false);
            }
            android.widget.Toast.makeText(context(), R.string.MeowXPrivacyPasscodeRequired, android.widget.Toast.LENGTH_SHORT).show();
            return;
          }
          MeowXPasscodeController c = new MeowXPasscodeController(context(), tdlib);
          MeowXPasscodeController.Args args = new MeowXPasscodeController.Args();
          args.mode = MeowXPasscodeController.MODE_UNLOCK;
          args.biometricsEnabled = privacy.isBiometricsEnabled();
          args.onUnlocked = new Runnable() {
            @Override
            public void run () {
              privacy.setShowHiddenChats(true);
            }
          };
          c.setArguments(args);
          UI.post(() -> {
            if (!navigateTo(c)) {
              UI.post(() -> navigateTo(c), 350L);
            }
          }, 350L);
          return;
        }
        privacy.setShowHiddenChats(now);
      }
      return;
    }
    if (id == R.id.btn_meowx_notifications) {
      TogglerView toggler = ((SettingView) v).getToggler();
      if (toggler != null) {
        boolean now = toggler.toggle(true);
        ListItem item = (ListItem) v.getTag();
        if (item != null) {
          item.setSelected(now);
        }
        // "Disable Notification": toggle ON means notifications disabled.
        MeowXPrivacy.instance().setNotificationsEnabled(!now);
      }
      return;
    }
    if (id == R.id.btn_meowx_show_hidden_message_notification) {
      TogglerView toggler = ((SettingView) v).getToggler();
      if (toggler != null) {
        boolean now = toggler.toggle(true);
        ListItem item = (ListItem) v.getTag();
        if (item != null) {
          item.setSelected(now);
        }
        // "Hide Hidden Message Notification": toggle ON means hidden message notifications are hidden.
        MeowXPrivacy.instance().setShowHiddenMessageNotification(now);
      }
      return;
    }
    if (id == R.id.btn_meowx_biometrics) {
      TogglerView toggler = ((SettingView) v).getToggler();
      if (toggler != null) {
        boolean now = toggler.toggle(true);
        ListItem item = (ListItem) v.getTag();
        if (item != null) {
          item.setSelected(now);
        }
        MeowXPrivacy privacy = MeowXPrivacy.instance();
        if (now && !BiometricAuthentication.isAvailable()) {
          toggler.toggle(false);
          if (item != null) {
            item.setSelected(false);
          }
          android.widget.Toast.makeText(context(), R.string.MeowXPrivacyBiometricsUnavailable, android.widget.Toast.LENGTH_SHORT).show();
          return;
        }
        privacy.setBiometricsEnabled(now);
      }
      return;
    }
    if (id == R.id.btn_meowx_auto_hide) {
      showAutoHideDialog();
      return;
    }
    if (id == R.id.btn_meowx_set_passcode || id == R.id.btn_meowx_change_passcode) {
      showPasscodeDialog(id == R.id.btn_meowx_change_passcode);
    } else if (id == R.id.btn_meowx_hide_chats) {
      UI.post(() -> {
        if (!navigateTo(new MeowXChatPickerController(context(), tdlib))) {
          UI.post(() -> navigateTo(new MeowXChatPickerController(context(), tdlib)), 350L);
        }
      }, 350L);
    }
  }

  private void showAutoHideDialog () {
    final MeowXPrivacy privacy = MeowXPrivacy.instance();
    int currentMode = privacy.getAutoHideMode();
    // Dialog positions MUST match the AUTO_HIDE_* mode constants (0..7) so that
    // the checked position and the selected mode are always in sync. Order:
    // Off, Instant, 1 Min, 5 Min, 30 Sec, 15 Min, 30 Min, Never.
    String[] options = {
      context().getString(R.string.MeowXPrivacyAutoHideOff),
      context().getString(R.string.MeowXPrivacyAutoHideInstant),
      context().getString(R.string.MeowXPrivacyAutoHide1Min),
      context().getString(R.string.MeowXPrivacyAutoHide5Min),
      context().getString(R.string.MeowXPrivacyAutoHide30Sec),
      context().getString(R.string.MeowXPrivacyAutoHide15Min),
      context().getString(R.string.MeowXPrivacyAutoHide30Min),
      context().getString(R.string.MeowXPrivacyAutoHideNever),
    };
    // Explicitly track which item the user tapped, so the OK button always
    // saves the user's actual selection regardless of how the dialog reports
    // the checked position.
    final int[] selected = { currentMode };
    android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(context(), Theme.dialogTheme());
    builder.setTitle(R.string.MeowXPrivacyAutoHide)
      .setSingleChoiceItems(options, currentMode, new DialogInterface.OnClickListener() {
        @Override
        public void onClick (DialogInterface dialog, int which) {
          if (which >= 0 && which < options.length) {
            selected[0] = which;
          }
        }
      })
      .setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
        @Override
        public void onClick (DialogInterface dialog, int which) {
          privacy.setAutoHideMode(selected[0]);
          rebuildItems();
        }
      })
      .setNegativeButton(android.R.string.cancel, null)
      .show();
  }

  private void askNewPasscode () {
    MeowXPasscodeController c = new MeowXPasscodeController(context(), tdlib);
    MeowXPasscodeController.Args args = new MeowXPasscodeController.Args();
    args.mode = MeowXPasscodeController.MODE_SETUP;
    args.titleRes = R.string.MeowXPrivacySetNewPIN;
    args.onPasscodeSet = new MeowXPasscodeController.StringCallback() {
      @Override
      public void onString(String pin) {
        MeowXPrivacy.instance().setPasscode(pin);
        rebuildItems();
      }
    };
    c.setArguments(args);
    UI.post(() -> {
      if (!navigateTo(c)) {
        UI.post(() -> navigateTo(c), 350L);
      }
    }, 350L);
  }

  private void showPasscodeDialog (boolean change) {
    final MeowXPrivacy privacy = MeowXPrivacy.instance();
    if (change && !privacy.hasPasscode()) {
      change = false;
    }
    if (!change) {
      askNewPasscode();
      return;
    }
    // Verify the current passcode before allowing a change.
    MeowXPasscodeController c = new MeowXPasscodeController(context(), tdlib);
    MeowXPasscodeController.Args args = new MeowXPasscodeController.Args();
    args.mode = MeowXPasscodeController.MODE_UNLOCK;
    args.biometricsEnabled = privacy.isBiometricsEnabled();
    args.unlockTitleRes = R.string.MeowXPrivacyEnterOldPasscode;
    args.onUnlocked = new Runnable() {
      @Override
      public void run () {
        askNewPasscode();
      }
    };
    c.setArguments(args);
    UI.post(() -> {
      if (!navigateTo(c)) {
        UI.post(() -> navigateTo(c), 350L);
      }
    }, 350L);
  }

}
