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
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.StringRes;
import androidx.core.os.CancellationSignal;

import org.thunderdog.challegram.R;
import org.thunderdog.challegram.component.passcode.PasscodeView;
import org.thunderdog.challegram.component.passcode.PinInputLayout;
import org.thunderdog.challegram.core.BiometricAuthentication;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.navigation.HeaderView;
import org.thunderdog.challegram.navigation.ViewController;
import org.thunderdog.challegram.support.ViewSupport;
import org.thunderdog.challegram.telegram.Tdlib;
import org.thunderdog.challegram.theme.ColorId;
import org.thunderdog.challegram.theme.Theme;
import org.thunderdog.challegram.tool.Screen;
import org.thunderdog.challegram.tool.UI;
import org.thunderdog.challegram.unsorted.MeowXPrivacy;
import org.thunderdog.challegram.unsorted.Passcode;
import org.thunderdog.challegram.util.PasscodeBuilder;
import org.thunderdog.challegram.widget.SwirlView;

import me.vkryl.android.widget.FrameLayoutFix;
import me.vkryl.core.ColorUtils;
import me.vkryl.core.StringUtils;

/**
 * Full-screen MeowX passcode UI.
 *
 * A PIN pad (digits 1-9, 0 and a cut/delete button) with an optional biometric button,
 * used to unlock the MeowX Privacy & Security session or to set/change the MeowX passcode.
 * The MeowX passcode is kept in the dedicated {@code meowx_privacy} SharedPreferences, isolated
 * from the built-in app passcode (Global Passcode is never touched).
 */
public class MeowXPasscodeController extends ViewController<MeowXPasscodeController.Args>
    implements PinInputLayout.Callback, PasscodeView.Callback, BiometricAuthentication.Callback {

  public static final int MODE_UNLOCK = 0;
  public static final int MODE_SETUP = 1;

  public static class Args {
    public int mode = MODE_UNLOCK;
    public Runnable onUnlocked;
    public StringCallback onPasscodeSet;
    @StringRes public int titleRes = R.string.MeowXPrivacyAndSecurity;
    @StringRes public int unlockTitleRes = R.string.MeowXPrivacyPasscodeRequired;
    public boolean biometricsEnabled;
  }

  public interface StringCallback {
    void onString(String s);
  }

  private FrameLayoutFix contentView;
  private PasscodeView passcodeView;
  private PinInputLayout pinLayout;
  private SwirlView biometricsView;

  private PasscodeBuilder pincode;
  private PasscodeBuilder confirmPasscode;
  private int state = Passcode.STATE_UNLOCK;

  private CancellationSignal biometricsSignal;
  private boolean isBiometricAuthenticationActive;
  private boolean biometricsScanCompleted;
  private boolean biometricsAutoAttempted;

  private boolean biometricsAvailable;

  public MeowXPasscodeController(Context context, Tdlib tdlib) {
    super(context, tdlib);
  }

  @Override
  public int getId() {
    return R.id.controller_meowx_passcode;
  }

  @Override
  protected int getHeaderIconColorId() {
    return ColorId.passcodeIcon;
  }

  @Override
  public void onFocus () {
    super.onFocus();
    // Re-assert the dynamic title so it always reflects the current mode
    // (Choose your PIN / Confirm your PIN / Enter your PIN to unlock / disable).
    final Args args = getArguments();
    if (args.mode == MODE_SETUP) {
      setName(args.titleRes != 0 ? args.titleRes : R.string.MeowXPrivacySetNewPIN);
      if (passcodeView != null) {
        passcodeView.setCustomTitle(Lang.getString(args.titleRes != 0 ? args.titleRes : R.string.MeowXPrivacySetNewPIN));
      }
    } else {
      setName(args.unlockTitleRes != 0 ? args.unlockTitleRes : R.string.MeowXPrivacyPasscodeRequired);
      if (passcodeView != null) {
        passcodeView.setCustomTitle(Lang.getString(args.unlockTitleRes != 0 ? args.unlockTitleRes : R.string.MeowXPrivacyPasscodeRequired));
      }
    }
  }

  @Override
  protected int getHeaderColorId() {
    return ColorId.passcode;
  }

  @Override
  protected int getHeaderTextColorId() {
    return ColorId.passcodeText;
  }

  @Override
  public boolean passNameToHeader() {
    return true;
  }

  @Override
  protected View onCreateView(Context context) {
    final Args args = getArguments();
    biometricsAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
      args.biometricsEnabled && BiometricAuthentication.isAvailable();

    contentView = new FrameLayoutFix(context);
    ViewSupport.setThemedBackground(contentView, ColorId.passcode, this);
    contentView.setLayoutParams(FrameLayoutFix.newParams(
      ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

    passcodeView = new PasscodeView(context);
    passcodeView.setCallback(this);
    passcodeView.setLayoutParams(FrameLayoutFix.newParams(
      ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    contentView.addView(passcodeView);

    pinLayout = new PinInputLayout(context());
    pinLayout.initWithFeedback(isPasscodeVisible());
    pinLayout.setCallback(this);
    FrameLayoutFix.LayoutParams pinParams = FrameLayoutFix.newParams(
      Screen.dp(PinInputLayout.BUTTON_WIDTH * 3), ViewGroup.LayoutParams.WRAP_CONTENT);
    pinParams.gravity = Gravity.CENTER_HORIZONTAL | Gravity.TOP;
    pinParams.topMargin = HeaderView.getSize(true) + Screen.dp(140f);
    pinLayout.setLayoutParams(pinParams);
    contentView.addView(pinLayout);

    if (biometricsAvailable) {
      biometricsView = new SwirlView(context);
      biometricsView.setOnClickListener(v -> attemptBiometrics());
      biometricsView.setColorFilter(ColorUtils.alphaColor(Theme.getSubtitleAlpha(), Theme.getColor(ColorId.passcodeIcon)));
      // Show the static fingerprint icon initially (not swirling) so the button
      // is always visible when idle; it only swirls during active authentication.
      biometricsView.setState(SwirlView.State.ON, false);
      // Add the biometric button inside the PIN pad grid (bottom left slot).
      pinLayout.setBiometricView(biometricsView);
    }

    setMode(args.mode);
    // Auto-attempt biometrics on the unlock screen before showing the PIN pad.
    // If the user cancels or biometrics fails, the PIN UI remains available.
    if (args.mode == MODE_UNLOCK && biometricsAvailable && args.biometricsEnabled && !biometricsAutoAttempted) {
      biometricsAutoAttempted = true;
      UI.post(this::attemptBiometrics, 100L);
    }
    return contentView;
  }

  private void setMode(int mode) {
    final Args args = getArguments();
    if (mode == MODE_SETUP) {
      state = Passcode.STATE_CHOOSE;
      setName(args.titleRes != 0 ? args.titleRes : R.string.MeowXPrivacySetNewPIN);
    } else {
      state = Passcode.STATE_UNLOCK;
      setName(args.unlockTitleRes != 0 ? args.unlockTitleRes : R.string.MeowXPrivacyPasscodeRequired);
    }
    passcodeView.setModeAndState(Passcode.MODE_PINCODE, state);
    // Set the custom title on the PasscodeView after setModeAndState(), which
    // clears any previous custom title. This is what the user actually sees as
    // the title text inside the passcode UI (not the header title).
    if (mode == MODE_SETUP) {
      passcodeView.setCustomTitle(Lang.getString(args.titleRes != 0 ? args.titleRes : R.string.MeowXPrivacySetNewPIN));
    } else {
      passcodeView.setCustomTitle(Lang.getString(args.unlockTitleRes != 0 ? args.unlockTitleRes : R.string.MeowXPrivacyPasscodeRequired));
    }
    if (biometricsView != null) {
      biometricsView.setVisibility(mode == MODE_UNLOCK ? View.VISIBLE : View.GONE);
    }
  }

  // -----------------------------------------------------------------
  // PIN input
  // -----------------------------------------------------------------

  @Override
  public void onPinAppend(int digit) {
    if (passcodeView.getPincodeOutput().isAnimating() || (pincode != null && pincode.getSize() >= Passcode.PINCODE_SIZE)) {
      return;
    }
    if (pincode == null) {
      pincode = new PasscodeBuilder();
    }
    pincode.append(digit);
    passcodeView.getPincodeOutput().append();

    if (pincode.getSize() == Passcode.PINCODE_SIZE) {
      verifyPincode(new PasscodeBuilder(pincode));
      pincode.clear();
    }
  }

  @Override
  public void onPinRemove() {
    if (passcodeView.getPincodeOutput().isAnimating()) {
      return;
    }
    if (pincode != null) {
      pincode.removeLast();
    }
    passcodeView.getPincodeOutput().remove();
  }

  @Override
  public boolean onPinRemoveAll() {
    if (passcodeView.getPincodeOutput().isAnimating()) {
      return false;
    }
    if (passcodeView.getPincodeOutput().removeAll()) {
      if (pincode != null) {
        pincode.clear();
      }
      return true;
    }
    return false;
  }

  @Override
  public void handlePincode (PasscodeBuilder pincode) {
    verifyPincode(pincode);
  }

  private void verifyPincode(PasscodeBuilder entered) {
    final Args args = getArguments();
    final MeowXPrivacy privacy = MeowXPrivacy.instance();

    if (args.mode == MODE_SETUP) {
      if (state == Passcode.STATE_CONFIRM) {
        if (entered.compare(confirmPasscode)) {
          privacy.setPasscode(entered.toString());
          if (args.onPasscodeSet != null) {
            args.onPasscodeSet.onString(entered.toString());
          }
          navigateBack();
        } else {
          UI.showToast(getMismatchString(), Toast.LENGTH_SHORT);
          UI.post(() -> passcodeView.getPincodeOutput().removeAll());
        }
        return;
      }
      // Choosing the passcode: remember it and ask for confirmation.
      confirmPasscode = new PasscodeBuilder(entered);
      state = Passcode.STATE_CONFIRM;
      passcodeView.setState(Passcode.STATE_CONFIRM);
      setName(R.string.ConfirmYourPIN);
      passcodeView.getPincodeOutput().removeAll();
      return;
    }

    // Unlock mode: verify against the stored MeowX passcode.
    if (privacy.checkPasscode(entered.toString())) {
      privacy.beginSuppression();
      privacy.setSessionUnlocked(true);
      // Navigate back first, then run the unlock callback. Delay onUnlocked
      // so the navigateBack() pop animation completes before we try to
      // navigateTo() the chat — otherwise navigateTo() sees isAnimating==true
      // and fails silently, and the chat never opens.
      UI.post(() -> {
        if (!navigateBack()) {
          UI.post(() -> navigateBack(), 350L);
        }
        if (args.onUnlocked != null) {
          UI.post(() -> {
            args.onUnlocked.run();
            privacy.endSuppression();
          }, 700L);
        } else {
          privacy.endSuppression();
        }
      }, 350L);
    } else {
      UI.showToast(R.string.MeowXPrivacyWrongPasscode, Toast.LENGTH_SHORT);
      UI.post(() -> passcodeView.getPincodeOutput().removeAll());
    }
  }

  private int getMismatchString() {
    return R.string.PasscodeMismatchPin;
  }

  // -----------------------------------------------------------------
  // Biometrics
  // -----------------------------------------------------------------

  private void attemptBiometrics() {
    if (!biometricsAvailable || isBiometricAuthenticationActive) {
      return;
    }
    String title = Lang.getString(R.string.MeowXPrivacyAndSecurity);
    String cancel = Lang.getString(R.string.CancelBiometrics);
    biometricsSignal = BiometricAuthentication.authenticate(context, title, cancel, false, this);
    isBiometricAuthenticationActive = true;
    if (biometricsView != null) {
      biometricsView.setState(SwirlView.State.ON, true);
    }
  }

  @Override
  public void onAuthenticated(boolean strong) {
    isBiometricAuthenticationActive = false;
    biometricsScanCompleted = true;
    if (biometricsView != null) {
      biometricsView.setState(SwirlView.State.ON, false);
    }
    MeowXPrivacy privacy = MeowXPrivacy.instance();
    privacy.beginSuppression();
    privacy.setSessionUnlocked(true);
    Args args = getArguments();
    // Navigate back first, then run the unlock callback with a delay so the
    // pop animation completes before navigateTo() is attempted.
    UI.post(() -> {
      if (!navigateBack()) {
        UI.post(() -> navigateBack(), 350L);
      }
      if (args.onUnlocked != null) {
        UI.post(() -> {
          args.onUnlocked.run();
          privacy.endSuppression();
        }, 700L);
      } else {
        privacy.endSuppression();
      }
    }, 350L);
  }

  @Override
  public void onAuthenticationError(CharSequence message, boolean isFatal) {
    isBiometricAuthenticationActive = false;
    biometricsSignal = null;
    if (biometricsView != null) {
      biometricsView.setState(SwirlView.State.ON, false);
    }
    UI.showToast(message != null ? message.toString() : Lang.getString(R.string.MeowXPrivacyWrongPasscode), Toast.LENGTH_SHORT);
  }

  // -----------------------------------------------------------------
  // Misc
  // -----------------------------------------------------------------

  @Override
  public boolean isPasscodeVisible() {
    return true;
  }

  @Override
  public void updateConfirmMode() {
    if (pinLayout != null) {
      pinLayout.setHasFeedback(isPasscodeVisible());
    }
  }

  @Override
  public void handlePattern(PasscodeBuilder pattern) {
    // Not used: this controller only handles PIN.
  }

  @Override
  public boolean inSetupMode() {
    Args args = getArguments();
    return args != null && args.mode == MODE_SETUP;
  }

  @Override
  public String makeBruteForceSuffix() {
    return null;
  }

  @Override
  public void onConfigurationChanged(android.content.res.Configuration newConfig) {
    super.onConfigurationChanged(newConfig);
    passcodeView.setOrientation(newConfig.orientation);
    if (pinLayout != null) {
      FrameLayoutFix.LayoutParams params = FrameLayoutFix.newParams(pinLayout.getLayoutParams());
      if (UI.getOrientation() == android.content.res.Configuration.ORIENTATION_LANDSCAPE) {
        params.gravity = Gravity.END | Gravity.TOP;
        params.topMargin = 0;
      } else {
        params.gravity = Gravity.CENTER_HORIZONTAL | Gravity.TOP;
        params.topMargin = HeaderView.getSize(true) + Screen.dp(140f);
      }
      pinLayout.updateHeights();
      pinLayout.setLayoutParams(params);
    }
  }

  @Override
  public void destroy() {
    if (biometricsSignal != null) {
      biometricsSignal.cancel();
      biometricsSignal = null;
    }
    isBiometricAuthenticationActive = false;
    biometricsAutoAttempted = false;
    super.destroy();
  }
}
