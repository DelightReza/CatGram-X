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

import org.thunderdog.challegram.R;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.component.base.SettingView;
import org.drinkless.tdlib.TdApi;
import org.thunderdog.challegram.telegram.Tdlib;
import org.thunderdog.challegram.unsorted.MeowXPrivacy;
import org.thunderdog.challegram.widget.CheckBoxView;
import org.thunderdog.challegram.v.CustomRecyclerView;

import java.util.ArrayList;
import java.util.List;

import tgx.td.ChatPosition;

/**
 * Picks which chats are hidden from or locked by MeowX Privacy. Each chat is a
 * checkbox row; the checked state reflects whether the chat is currently
 * hidden or locked and tapping a row flips it.
 */
public class MeowXChatPickerController extends RecyclerViewController<Void> implements View.OnClickListener {
  private SettingsAdapter adapter;

  public MeowXChatPickerController (Context context, Tdlib tdlib) {
    super(context, tdlib);
  }

  @Override
  public int getId () {
    return R.id.controller_meowx_chat_picker;
  }

  @Override
  public CharSequence getName () {
    return Lang.getString(R.string.MeowXPrivacyHideChats);
  }

  @Override
  protected void onCreateView (Context context, CustomRecyclerView recyclerView) {
    adapter = new SettingsAdapter(this);
    recyclerView.setAdapter(adapter);
    loadChats();
  }

  private void loadChats () {
    final List<ListItem> items = new ArrayList<>();
    final int[] loaded = { 0 };
    Runnable onLoaded = () -> {
      loaded[0]++;
      if (loaded[0] == 2) {
        runOnUiThreadOptional(() -> {
          if (items.isEmpty()) {
            adapter.setItems(new ListItem[] {
              new ListItem(ListItem.TYPE_DESCRIPTION, 0, 0, R.string.MeowXPrivacyNoChats)
            }, false);
          } else {
            adapter.setItems(items.toArray(new ListItem[0]), false);
          }
        });
      }
    };
    tdlib.getAllChats(ChatPosition.CHAT_LIST_MAIN, chat -> {
      long chatId = chat.id;
      boolean selected = MeowXPrivacy.instance().isChatHidden(chatId);
      ListItem item = new ListItem(ListItem.TYPE_CHECKBOX_OPTION_WITH_AVATAR, 0, 0, chat.title, 0, selected);
      item.setData(chat);
      item.setLongValue(chatId);
      // Hidden chats first (priority), then the rest
      if (selected) {
        items.add(0, item);
      } else {
        items.add(item);
      }
    }, ok -> onLoaded.run(), false);
    tdlib.getAllChats(ChatPosition.CHAT_LIST_ARCHIVE, chat -> {
      long chatId = chat.id;
      boolean selected = MeowXPrivacy.instance().isChatHidden(chatId);
      ListItem item = new ListItem(ListItem.TYPE_CHECKBOX_OPTION_WITH_AVATAR, 0, 0, chat.title, 0, selected);
      item.setData(chat);
      item.setLongValue(chatId);
      // Hidden chats first (priority), then the rest
      if (selected) {
        items.add(0, item);
      } else {
        items.add(item);
      }
    }, ok -> onLoaded.run(), false);
  }

  @Override
  public void onClick (View v) {
    if (v instanceof SettingView) {
      ListItem item = (ListItem) v.getTag();
      if (item != null) {
        CheckBoxView checkBox = ((SettingView) v).findCheckBox();
        if (checkBox != null) {
          boolean now = checkBox.toggle();
          item.setSelected(now);
          long chatId = item.getLongValue();
          MeowXPrivacy.instance().setChatHidden(chatId, now);
          return;
        }
      }
    }
  }
}
