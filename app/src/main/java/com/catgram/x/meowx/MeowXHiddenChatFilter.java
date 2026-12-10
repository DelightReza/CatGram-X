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

import org.drinkless.tdlib.TdApi;
import org.thunderdog.challegram.telegram.ChatFilter;
import org.thunderdog.challegram.telegram.Tdlib;

import me.vkryl.core.lambda.Filter;

public class MeowXHiddenChatFilter implements ChatFilter {

    private final Tdlib tdlib;
    private final MeowXPrivacyVaultManager vaultManager;
    private final long accountId;

    public MeowXHiddenChatFilter(Tdlib tdlib) {
        this.tdlib = tdlib;
        this.vaultManager = MeowXPrivacyVaultManager.getInstance();
        this.accountId = tdlib.id();
    }

    @Override
    public boolean accept(TdApi.Chat chat) {
        if (chat == null) return false;

        // When revealed, show all chats
        if (vaultManager.isHiddenChatsRevealed()) {
            return true;
        }

        // Filter out hidden chats
        return !vaultManager.isChatHidden(accountId, chat.id);
    }

    @Override
    public int getTotalStringRes() {
        return vaultManager.isHiddenChatsRevealed() ?
            org.thunderdog.challegram.R.string.xChats :
            org.thunderdog.challegram.R.string.xChats;
    }

    @Override
    public int getEmptyStringRes() {
        return vaultManager.isHiddenChatsRevealed() ?
            org.thunderdog.challegram.R.string.NoChats :
            org.thunderdog.challegram.R.string.NoChats;
    }
}