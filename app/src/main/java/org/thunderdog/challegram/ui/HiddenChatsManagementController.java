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

import com.catgram.x.meowx.MeowXPrivacyVaultManager;

import org.drinkless.tdlib.TdApi;
import org.thunderdog.challegram.R;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.data.TD;
import org.thunderdog.challegram.navigation.ViewController;
import org.thunderdog.challegram.telegram.Tdlib;
import org.thunderdog.challegram.telegram.TdlibUi;
import org.thunderdog.challegram.theme.ColorId;
import org.thunderdog.challegram.tool.UI;
import org.thunderdog.challegram.ui.SettingsAdapter;
import org.thunderdog.challegram.ui.ListItem;
import org.thunderdog.challegram.component.base.SettingView;
import org.thunderdog.challegram.v.CustomRecyclerView;

import java.util.ArrayList;
import java.util.List;

public class HiddenChatsManagementController extends RecyclerViewController<Void> implements View.OnClickListener, ViewController.SettingsIntDelegate {

    private final MeowXPrivacyVaultManager vaultManager;
    private SettingsAdapter adapter;
    private List<TdApi.Chat> hiddenChats;
    private boolean isSelectionMode;
    private final List<Long> selectedChatIds = new ArrayList<>();

    public HiddenChatsManagementController(Context context, Tdlib tdlib) {
        super(context, tdlib);
        this.vaultManager = MeowXPrivacyVaultManager.getInstance();
        this.hiddenChats = new ArrayList<>();
    }

    @Override
    public int getId() {
        return R.id.controller_hiddenChatsManagement;
    }

    @Override
    public CharSequence getName() {
        return Lang.getString(R.string.CatGramXHiddenChats);
    }

    @Override
    protected void onCreateView(Context context, CustomRecyclerView recyclerView) {
        adapter = new SettingsAdapter(this) {
            @Override
            public void setValuedSetting(ListItem item, SettingView v, boolean isUpdate) {
                // Not used for chat items
            }
        };

        loadHiddenChats();

        refreshList();
        recyclerView.setAdapter(adapter);
    }

    private void loadHiddenChats() {
        long accountId = tdlib.id();
        long[] hiddenChatIds = vaultManager.getHiddenChatIds(accountId);

        if (hiddenChatIds.length == 0) {
            hiddenChats.clear();
            refreshList();
            return;
        }

        hiddenChats.clear();
        int loadedCount = 0;
        for (long chatId : hiddenChatIds) {
            tdlib.send(new TdApi.GetChat(chatId), (result) -> runOnUiThreadOptional(() -> {
                if (result instanceof TdApi.Chat) {
                    hiddenChats.add(result);
                }
                loadedCount++;
                if (loadedCount == hiddenChatIds.length) {
                    refreshList();
                }
            }), UI::showError);
        }
    }

    private void refreshList() {
        List<ListItem> items = new ArrayList<>();

        items.add(new ListItem(ListItem.TYPE_SHADOW_TOP));

        if (hiddenChats.isEmpty()) {
            items.add(new ListItem(ListItem.TYPE_EMPTY_OFFSET_SMALL));
            items.add(new ListItem(ListItem.TYPE_DESCRIPTION, 0, 0, R.string.CatGramXHiddenChatsEmpty));
            items.add(new ListItem(ListItem.TYPE_DESCRIPTION, 0, 0, R.string.CatGramXHiddenChatsInfo));
        } else {
            if (isSelectionMode) {
                items.add(new ListItem(ListItem.TYPE_SETTING, R.id.btn_selectAll, 0, Lang.getString(R.string.SelectAll)));
                items.add(new ListItem(ListItem.TYPE_SEPARATOR_FULL));
                items.add(new ListItem(ListItem.TYPE_SETTING, R.id.btn_deselectAll, 0, Lang.getString(R.string.DeselectAll)));
                items.add(new ListItem(ListItem.TYPE_SEPARATOR_FULL));
                items.add(new ListItem(ListItem.TYPE_SETTING, R.id.btn_unhideSelected, 0, Lang.getString(R.string.CatGramXUnhideSelected)).setTextColorId(ColorId.textNegative));
                items.add(new ListItem(ListItem.TYPE_SEPARATOR_FULL));
                items.add(new ListItem(ListItem.TYPE_SETTING, R.id.btn_lockSelected, 0, Lang.getString(R.string.CatGramXLockSelected)));
                items.add(new ListItem(ListItem.TYPE_SEPARATOR_FULL));
                items.add(new ListItem(ListItem.TYPE_SETTING, R.id.btn_cancelSelection, 0, Lang.getString(R.string.Cancel)));
                items.add(new ListItem(ListItem.TYPE_SHADOW_BOTTOM));
            }

            for (TdApi.Chat chat : hiddenChats) {
                boolean selected = selectedChatIds.contains(chat.id);
                items.add(createChatItem(chat, selected));
            }
        }

        items.add(new ListItem(ListItem.TYPE_SHADOW_BOTTOM));
        adapter.setItems(items, false);
    }

    private ListItem createChatItem(TdApi.Chat chat, boolean selected) {
        ListItem item = new ListItem(ListItem.TYPE_SETTING, 0, 0, tdlib.chatTitle(chat)).setLongId(chat.id);
        item.setData(chat);
        if (selected) {
            item.setTextColorId(ColorId.textLight);
            item.setIconRes(R.drawable.baseline_check_circle_24);
        } else {
            item.setIconRes(vaultManager.isChatLocked(tdlib.id(), chat.id) ? R.drawable.baseline_lock_24 : R.drawable.baseline_eye_off_24);
        }
        return item;
    }

    @Override
    public void onClick(View v) {
        int id = v.getId();

        if (id == R.id.btn_selectAll) {
            selectedChatIds.clear();
            for (TdApi.Chat chat : hiddenChats) {
                selectedChatIds.add(chat.id);
            }
            isSelectionMode = true;
            refreshList();
        } else if (id == R.id.btn_deselectAll) {
            selectedChatIds.clear();
            refreshList();
        } else if (id == R.id.btn_unhideSelected) {
            unhideSelected();
        } else if (id == R.id.btn_lockSelected) {
            lockSelected();
        } else if (id == R.id.btn_cancelSelection) {
            isSelectionMode = false;
            selectedChatIds.clear();
            refreshList();
        } else {
            // Chat item clicked
            Object tag = v.getTag();
            if (tag instanceof ListItem) {
                ListItem item = (ListItem) tag;
                Object data = item.getData();
                if (data instanceof TdApi.Chat) {
                    TdApi.Chat chat = (TdApi.Chat) data;
                    if (isSelectionMode) {
                        if (selectedChatIds.contains(chat.id)) {
                            selectedChatIds.remove(chat.id);
                        } else {
                            selectedChatIds.add(chat.id);
                        }
                        refreshList();
                    } else {
                        // Open chat - will trigger lock interception if locked
                        tdlib.ui().openChat(this, chat.id, null);
                    }
                }
            }
        }
    }

    private void unhideSelected() {
        long accountId = tdlib.id();
        for (long chatId : selectedChatIds) {
            vaultManager.unhideChat(accountId, chatId);
        }
        selectedChatIds.clear();
        isSelectionMode = false;
        loadHiddenChats();
        UI.showToast(R.string.CatGramXChatsUnhidden, Toast.LENGTH_SHORT);
    }

    private void lockSelected() {
        long accountId = tdlib.id();
        for (long chatId : selectedChatIds) {
            vaultManager.lockChat(accountId, chatId);
        }
        selectedChatIds.clear();
        isSelectionMode = false;
        loadHiddenChats();
        UI.showToast(R.string.CatGramXChatsLocked, Toast.LENGTH_SHORT);
    }

    @Override
    public void onApplySettings(@androidx.annotation.IdRes int id, android.util.SparseIntArray result) {
        // Not used
    }
}