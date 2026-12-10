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

import androidx.annotation.NonNull;

import com.catgram.x.meowx.MeowXPrivacyVaultManager;

import org.drinkless.tdlib.TdApi;
import org.thunderdog.challegram.R;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.telegram.Tdlib;
import org.thunderdog.challegram.telegram.TdlibAccount;
import org.thunderdog.challegram.telegram.TdlibManager;
import org.thunderdog.challegram.theme.ColorId;
import org.thunderdog.challegram.tool.UI;
import org.thunderdog.challegram.ui.SettingsAdapter;
import org.thunderdog.challegram.ui.ListItem;
import org.thunderdog.challegram.component.base.SettingView;
import org.thunderdog.challegram.v.CustomRecyclerView;

import java.util.ArrayList;
import java.util.List;

public class HiddenAccountsController extends RecyclerViewController<Void> implements View.OnClickListener {

    private final MeowXPrivacyVaultManager vaultManager;
    private SettingsAdapter adapter;
    private List<TdlibAccount> accounts;
    private boolean isSelectionMode;
    private final List<Long> selectedAccountIds = new ArrayList<>();

    public HiddenAccountsController(Context context, Tdlib tdlib) {
        super(context, tdlib);
        this.vaultManager = MeowXPrivacyVaultManager.getInstance();
        this.accounts = new ArrayList<>();
    }

    @Override
    public int getId() {
        return R.id.controller_hiddenAccounts;
    }

    @Override
    public CharSequence getName() {
        return Lang.getString(R.string.CatGramXHiddenAccounts);
    }

    @Override
    protected void onCreateView(Context context, CustomRecyclerView recyclerView) {
        adapter = new SettingsAdapter(this) {
            @Override
            public void setValuedSetting(ListItem item, SettingView v, boolean isUpdate) {
                // Not used for account items
            }
        };

        loadAccounts();
        refreshList();
        recyclerView.setAdapter(adapter);
    }

    private void loadAccounts() {
        accounts.clear();
        TdlibManager manager = TdlibManager.instance();
        for (TdlibAccount account : manager.getActiveAccounts()) {
            accounts.add(account);
        }
        refreshList();
    }

    private void refreshList() {
        List<ListItem> items = new ArrayList<>();

        items.add(new ListItem(ListItem.TYPE_SHADOW_TOP));

        if (accounts.isEmpty()) {
            items.add(new ListItem(ListItem.TYPE_EMPTY_OFFSET_SMALL));
            items.add(new ListItem(ListItem.TYPE_DESCRIPTION, 0, 0, R.string.CatGramXHiddenAccountsEmpty));
            items.add(new ListItem(ListItem.TYPE_DESCRIPTION, 0, 0, R.string.CatGramXHiddenAccountsInfo));
        } else {
            if (isSelectionMode) {
                items.add(new ListItem(ListItem.TYPE_SETTING, R.id.btn_selectAll, 0, Lang.getString(R.string.SelectAll)));
                items.add(new ListItem(ListItem.TYPE_SEPARATOR_FULL));
                items.add(new ListItem(ListItem.TYPE_SETTING, R.id.btn_deselectAll, 0, Lang.getString(R.string.DeselectAll)));
                items.add(new ListItem(ListItem.TYPE_SEPARATOR_FULL));
                items.add(new ListItem(ListItem.TYPE_SETTING, R.id.btn_hideSelected, 0, Lang.getString(R.string.CatGramXHideSelected)).setTextColorId(ColorId.textNegative));
                items.add(new ListItem(ListItem.TYPE_SEPARATOR_FULL));
                items.add(new ListItem(ListItem.TYPE_SETTING, R.id.btn_unhideSelected, 0, Lang.getString(R.string.CatGramXUnhideSelected)));
                items.add(new ListItem(ListItem.TYPE_SEPARATOR_FULL));
                items.add(new ListItem(ListItem.TYPE_SETTING, R.id.btn_cancelSelection, 0, Lang.getString(R.string.Cancel)));
                items.add(new ListItem(ListItem.TYPE_SHADOW_BOTTOM));
            }

            for (TdlibAccount account : accounts) {
                boolean isHidden = vaultManager.isAccountHidden(account.id);
                boolean selected = selectedAccountIds.contains(account.id);

                items.add(createAccountItem(account, isHidden, selected));
            }
        }

        items.add(new ListItem(ListItem.TYPE_SHADOW_BOTTOM));
        adapter.setItems(items, false);
    }

    private ListItem createAccountItem(TdlibAccount account, boolean isHidden, boolean selected) {
        ListItem item = new ListItem(ListItem.TYPE_SETTING, 0, 0, account.getName());
        item.setData(account.id);
        if (selected) {
            item.setTextColorId(ColorId.textLight);
            item.setIconRes(R.drawable.baseline_check_circle_24);
        } else {
            item.setIconRes(isHidden ? R.drawable.baseline_eye_off_24 : R.drawable.baseline_visibility_24);
        }
        return item;
    }

    @Override
    public void onClick(View v) {
        int id = v.getId();

        if (id == R.id.btn_selectAll) {
            selectedAccountIds.clear();
            for (TdlibAccount account : accounts) {
                selectedAccountIds.add((long) account.id);
            }
            isSelectionMode = true;
            refreshList();
        } else if (id == R.id.btn_deselectAll) {
            selectedAccountIds.clear();
            refreshList();
        } else if (id == R.id.btn_hideSelected) {
            hideSelected();
        } else if (id == R.id.btn_unhideSelected) {
            unhideSelected();
        } else if (id == R.id.btn_cancelSelection) {
            isSelectionMode = false;
            selectedAccountIds.clear();
            refreshList();
        } else {
            // Account item clicked
            Object tag = v.getTag();
            if (tag instanceof ListItem) {
                ListItem item = (ListItem) tag;
                Object data = item.getData();
                if (data instanceof Long) {
                    long accountId = (Long) data;
                    if (isSelectionMode) {
                        if (selectedAccountIds.contains(accountId)) {
                            selectedAccountIds.remove(accountId);
                        } else {
                            selectedAccountIds.add(accountId);
                        }
                        refreshList();
                    } else {
                        // Switch to this account
                        TdlibManager.instance().changePreferredAccountId((int) accountId, TdlibManager.SWITCH_REASON_USER_CLICK, null);
                        navigateBack();
                    }
                }
            }
        }
    }

    private void hideSelected() {
        for (long accountId : selectedAccountIds) {
            vaultManager.hideAccount(accountId);
        }
        selectedAccountIds.clear();
        isSelectionMode = false;
        loadAccounts();
        UI.showToast(R.string.CatGramXAccountsHidden);
    }

    private void unhideSelected() {
        for (long accountId : selectedAccountIds) {
            vaultManager.unhideAccount(accountId);
        }
        selectedAccountIds.clear();
        isSelectionMode = false;
        loadAccounts();
        UI.showToast(R.string.CatGramXAccountsUnhidden);
    }
}