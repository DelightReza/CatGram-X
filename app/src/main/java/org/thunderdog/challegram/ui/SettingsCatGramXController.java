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
import android.view.View;

import org.thunderdog.challegram.BuildConfig;
import org.thunderdog.challegram.R;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.telegram.Tdlib;
import org.thunderdog.challegram.telegram.TdlibUi;
import org.thunderdog.challegram.theme.Theme;
import org.thunderdog.challegram.v.CustomRecyclerView;

import org.thunderdog.challegram.unsorted.Settings;

public class SettingsCatGramXController extends RecyclerViewController<Void> implements View.OnClickListener {
  public SettingsCatGramXController (Context context, Tdlib tdlib) {
    super(context, tdlib);
  }

  @Override
  public int getId () {
    return R.id.controller_catgramx;
  }

  @Override
  public CharSequence getName () {
    return Lang.getString(R.string.CatGramXTitle);
  }

  @Override
  protected void onCreateView (Context context, CustomRecyclerView recyclerView) {
    SettingsAdapter adapter = new SettingsAdapter(this);
    adapter.setItems(new ListItem[] {
      new ListItem(ListItem.TYPE_SHADOW_TOP),
      // MeowX Privacy & Security — always at the top, above About.
      new ListItem(ListItem.TYPE_SETTING, R.id.btn_meowx_privacy, R.drawable.baseline_lock_24, R.string.MeowXPrivacyAndSecurity),
      new ListItem(ListItem.TYPE_SEPARATOR),
      // About section.
      new ListItem(ListItem.TYPE_HEADER, 0, 0, R.string.CatGramXAbout).setGravity(android.view.Gravity.CENTER_HORIZONTAL | android.view.Gravity.CENTER_VERTICAL),
      new ListItem(ListItem.TYPE_SEPARATOR),
      // GitHub — part of the About footer, clickable row (not a heavy button).
      new ListItem(ListItem.TYPE_SETTING, R.id.btn_catgramx_github, R.drawable.baseline_github_24, R.string.CatGramXGitHub),
      // Description comes after GitHub row, then footer info — centred.
      new ListItem(ListItem.TYPE_DESCRIPTION, 0, 0, Lang.getString(R.string.CatGramXAboutText, BuildConfig.ORIGINAL_VERSION_NAME)).setGravity(android.view.Gravity.CENTER_HORIZONTAL | android.view.Gravity.CENTER_VERTICAL),
      new ListItem(ListItem.TYPE_DESCRIPTION, 0, 0, R.string.CatGramXFooterInfo).setGravity(android.view.Gravity.CENTER_HORIZONTAL | android.view.Gravity.CENTER_VERTICAL),
      new ListItem(ListItem.TYPE_SHADOW_BOTTOM)
    }, false);
    recyclerView.setAdapter(adapter);
  }

  @Override
  public void onClick (View v) {
    if (v.getId() == R.id.btn_catgramx_github) {
      tdlib.ui().openUrl(this, "https://github.com/DelightReza/CatGram-X",
        new TdlibUi.UrlOpenParameters().disableInstantView());
    } else if (v.getId() == R.id.btn_meowx_privacy) {
      navigateTo(new MeowXPrivacyController(context(), tdlib));
    }
  }
}
