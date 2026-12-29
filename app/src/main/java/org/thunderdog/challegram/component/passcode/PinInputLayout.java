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
 *
 * File created on 08/08/2015 at 16:55
 */
package org.thunderdog.challegram.component.passcode;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

import org.thunderdog.challegram.navigation.HeaderView;
import org.thunderdog.challegram.tool.Screen;
import org.thunderdog.challegram.tool.UI;

import me.vkryl.android.widget.FrameLayoutFix;

public class PinInputLayout extends FrameLayoutFix implements View.OnClickListener, View.OnLongClickListener {
  public static final int BUTTON_WIDTH = 106;
  private static final int BUTTON_HEIGHT = 82;

  private Callback callback;
  private boolean hasFeedback;
  private View biometricView;

  public PinInputLayout (Context context) {
    super(context);
  }

  /**
   * Set the biometric view to show in the bottom-left slot of the PIN pad.
   * Works whether called before or after {@link #initWithFeedback(boolean)}.
   * Never adds the same view twice; replacing or nulling removes the old one.
   */
  public void setBiometricView (View biometricView) {
    // Remove existing biometric view if it's a child (handles replacement / null)
    if (this.biometricView != null) {
      removeView(this.biometricView);
    }
    this.biometricView = biometricView;
    if (biometricView == null) {
      requestLayout();
      return;
    }
    layoutBiometricView();
    // If buttons already exist, add now; otherwise fillButtons() will add it.
    if (getChildCount() > 0 && indexOfChild(biometricView) < 0) {
      addView(biometricView);
    }
    requestLayout();
  }

  /**
   * Shared layout for the biometric view: 58dp, centered in the bottom-left
   * slot, nudged down a touch beside the "0" button. Used by both
   * setBiometricView() and updateHeights().
   */
  private void layoutBiometricView () {
    if (biometricView == null) {
      return;
    }
    int bioSize = Screen.dp(58);
    int slotWidth = Screen.dp(BUTTON_WIDTH);
    int leftMargin = (slotWidth - bioSize) / 2;
    int buttonHeight = getButtonHeight();
    int cy = buttonHeight * 3; // bottom row top
    FrameLayoutFix.LayoutParams params = (FrameLayoutFix.LayoutParams) biometricView.getLayoutParams();
    if (params == null) {
      params = FrameLayoutFix.newParams(bioSize, bioSize);
    } else {
      params.width = bioSize;
      params.height = bioSize;
    }
    params.setMargins(leftMargin, cy + Screen.dp(8), 0, 0);
    biometricView.setLayoutParams(params);
  }

  public void initWithFeedback (boolean hasFeedback) {
    this.hasFeedback = hasFeedback;
    fillButtons();
    setLayoutParams(new ViewGroup.LayoutParams(Screen.dp(BUTTON_WIDTH * 3), ViewGroup.LayoutParams.MATCH_PARENT));
  }

  public void setCallback (Callback callback) {
    this.callback = callback;
  }

  public void setHasFeedback (boolean hasFeedback) {
    if (this.hasFeedback != hasFeedback) {
      this.hasFeedback = hasFeedback;
      for (int i = 0; i < getChildCount(); i++) {
        View v = getChildAt(i);
        if (v != null && v instanceof PinButtonView) {
          ((PinButtonView) v).setHasFeedback(hasFeedback);
        }
      }
    }
  }

  private int buttonHeight;

  private void fillButtons () {
    PinButtonView view;
    FrameLayoutFix.LayoutParams params;

    int cx = 0;
    int cy = 0;

    int buttonWidth = Screen.dp(BUTTON_WIDTH);
    buttonHeight = getButtonHeight();

    for (int i = 0, number = 1; i < 9; number++) {
      params = FrameLayoutFix.newParams(buttonWidth, buttonHeight);
      params.setMargins(cx, cy, 0, 0);

      view = new PinButtonView(getContext());
      view.setHasFeedback(hasFeedback);
      view.setId(number);
      view.setNumber(number);
      view.setOnClickListener(this);
      view.setLayoutParams(params);

      addView(view);

      i++;

      if (i % 3 == 0) {
        cx = 0;
        cy += buttonHeight;
      } else {
        cx += buttonWidth;
      }
    }

    // Bottom row: biometric (left), 0 (middle), backspace/delete (right)
    // After the 3x3 loop, cy is already at row 3 (3 * buttonHeight).

    // Backspace — right slot
    cx = buttonWidth * 2;
    params = FrameLayoutFix.newParams(buttonWidth, buttonHeight);
    params.setMargins(cx, cy, 0, 0);

    view = new PinButtonView(getContext());
    view.setHasFeedback(hasFeedback);
    view.setId(-1);
    view.setNumber(-1);
    view.setOnClickListener(this);
    view.setOnLongClickListener(this);
    view.setLayoutParams(params);

    addView(view);

    // "0" — middle slot
    cx = buttonWidth;
    params = FrameLayoutFix.newParams(buttonWidth, buttonHeight);
    params.setMargins(cx, cy, 0, 0);

    view = new PinButtonView(getContext());
    view.setHasFeedback(hasFeedback);
    view.setId(0);
    view.setNumber(0);
    view.setOnClickListener(this);
    view.setLayoutParams(params);

    addView(view);

    // Biometric view — left slot (cx = 0), added if already set via setBiometricView()
    if (biometricView != null && indexOfChild(biometricView) < 0) {
      layoutBiometricView();
      addView(biometricView);
    }
  }

  public void updateHeights () {
    buttonHeight = getButtonHeight();
    int cy = 0;
    int buttonCount = 0;
    for (int i = 0; i < getChildCount(); i++) {
      View view = getChildAt(i);
      if (view == biometricView) {
        // Keep biometric view at its fixed 58dp size; don't stretch to row height.
        continue;
      }
      FrameLayoutFix.LayoutParams params = (FrameLayoutFix.LayoutParams) view.getLayoutParams();
      params.height = buttonHeight;
      params.topMargin = cy;
      buttonCount++;
      if (buttonCount % 3 == 0) {
        cy += buttonHeight;
      }
    }
    layoutBiometricView();
  }

  public int getButtonsHeight () {
    return buttonHeight * 4;
  }

  private int getButtonHeight () {
    int availableHeight = Screen.currentActualHeight() - HeaderView.getSize(false) - (UI.isLandscape() ? 0 : Screen.dp(156f) + Screen.dp(32));
    float height = Screen.dpf(BUTTON_HEIGHT);
    float factor = (float) availableHeight / (height * 4f);
    return (int) (height * Math.min(factor, 1.2f));
  }

  @Override
  public void onClick (View v) {
    if (callback != null) {
      if (v.getId() == -1) {
        callback.onPinRemove();
      } else {
        callback.onPinAppend(v.getId());
      }
      UI.hapticVibrate(v, false);
    }
  }

  /*@Override
  protected void onMeasure (int widthMeasureSpec, int heightMeasureSpec) {
    ViewGroup.LayoutParams p = getLayoutParams();
    setMeasuredDimension(MeasureSpec.makeMeasureSpec(p.width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(p.height, MeasureSpec.EXACTLY));
  }

  @Override
  protected void onLayout (boolean changed, int l, int t, int r, int b) {
    for (int i = 0; i < getChildCount(); i++) {
      View v = getChildAt(i);
      MarginLayoutParams mp = (MarginLayoutParams) v.getLayoutParams();
      v.measure(MeasureSpec.makeMeasureSpec(mp.width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(mp.height, MeasureSpec.EXACTLY));
      v.layout(mp.leftMargin, mp.topMargin, mp.leftMargin + mp.width, mp.topMargin + mp.height);
    }
  }*/

  @Override
  public boolean onLongClick (View v) {
    return callback != null && callback.onPinRemoveAll();
  }

  public interface Callback {
    void onPinRemove ();
    boolean onPinRemoveAll ();
    void onPinAppend (int number);
  }
}
