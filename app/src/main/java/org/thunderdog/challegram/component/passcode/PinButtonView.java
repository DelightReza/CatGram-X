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
 * File created on 08/08/2015 at 16:42
 */
package org.thunderdog.challegram.component.passcode;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.view.View;

import org.thunderdog.challegram.R;
import org.thunderdog.challegram.U;
import org.thunderdog.challegram.theme.ColorId;
import org.thunderdog.challegram.theme.Theme;
import org.thunderdog.challegram.tool.Drawables;
import org.thunderdog.challegram.tool.Fonts;
import org.thunderdog.challegram.tool.PorterDuffPaint;
import org.thunderdog.challegram.tool.Screen;
import org.thunderdog.challegram.tool.Views;

public class PinButtonView extends View {
  private int number;
  private Drawable icon;

  private static final float TEXT_SIZE_BIG = 34f;

  /** Own paint instance with a slightly lighter weight (Roboto Medium via sans-serif-light). */
  private final Paint digitPaint;

  public PinButtonView (Context context) {
    super(context);
    Views.setClickable(this);
    digitPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    digitPaint.setTypeface(Fonts.getRobotoMedium());
  }

  public void setHasFeedback (boolean has) {
    setBackgroundResource(has ? R.drawable.bg_btn_pin : R.drawable.transparent);
  }

  public void setNumber (int number) {
    this.number = number;
  }

  public String getNumber () {
    return String.valueOf(number);
  }

  @SuppressWarnings(value = "SpellCheckingInspection")
  public String getCodes () {
    switch (number) {
      case 0:
        return "+";
      case 1:
        return "";
      case 2:
        return "ABC";
      case 3:
        return "DEF";
      case 4:
        return "GHI";
      case 5:
        return "JKL";
      case 6:
        return "MNO";
      case 7:
        return "PQRS";
      case 8:
        return "TUV";
      case 9:
        return "WXYZ";
      default:
        return null;
    }
  }

  @Override
  protected void onLayout (boolean changed, int left, int top, int right, int bottom) {
    super.onLayout(changed, left, top, right, bottom);
    if (changed) {
      buildLayout();
    }
  }

  private float bigLeft, bigTop;

  private void buildLayout () {
    float totalWidth = getMeasuredWidth();
    float totalHeight = getMeasuredHeight();

    float centerX = totalWidth * .5f;
    float centerY = totalHeight * .5f;

    digitPaint.setTextSize(Screen.dpf(TEXT_SIZE_BIG));

    if (number == -1) {
      if (icon == null) {
        icon = Drawables.get(getResources(), R.drawable.baseline_backspace_24);
      }
      // Center the backspace icon both ways, no upward offset.
      bigLeft = centerX - icon.getMinimumWidth() * .5f;
      bigTop = centerY - icon.getMinimumHeight() * .5f;
      return;
    }

    // Center the digit horizontally.
    String digit = getNumber();
    bigLeft = centerX - U.measureText(digit, digitPaint) * .5f;

    // Center the digit vertically using font metrics so the cap height sits
    // in the middle of the button regardless of ascender/descender.
    Paint.FontMetricsInt fmi = digitPaint.getFontMetricsInt();
    bigTop = centerY - (fmi.bottom + fmi.top) / 2.0f;
  }

  @Override
  protected void onDraw (Canvas c) {
    if (number == -1) {
      Drawables.draw(c, icon, bigLeft, bigTop, PorterDuffPaint.get(ColorId.passcodeText));
    } else {
      digitPaint.setColor(Theme.getColor(ColorId.passcodeText));
      c.drawText(getNumber(), bigLeft, bigTop, digitPaint);
    }
  }
}
