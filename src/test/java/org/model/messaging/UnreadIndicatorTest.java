package org.model.messaging;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.managers.AgentManager;
import org.managers.UserAccountStore;
import org.model.UserAccount;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@Disabled("HW8 Week 2: unread message indicator")
class UnreadIndicatorTest {
    @Test
    void countsOnlyTheAuthenticatedRecipientsUnreadMessagesWithoutOpeningThem() {
        var accounts = mock(UserAccountStore.class);
        var store = mock(MessageStore.class);
        var user = new UserAccount("ghost", false);
        when(accounts.getUser("ghost")).thenReturn(user);
        when(accounts.getUsers()).thenReturn(List.of(user));
        var service = new AuthenticatedMessageService(mock(AgentManager.class), accounts, store, user);
        var unread = new Message(7, "sender", 1, "Ghost", "Body", LocalDateTime.now());
        var read = new Message(8, "sender", 1, "Ghost", "Body", LocalDateTime.now(), true);
        when(store.findForRecipient("ghost")).thenReturn(List.of(unread, read));
        assertEquals(1, service.unreadCount());
        verify(store).findForRecipient("ghost");
        verify(store, never()).markAsRead(anyLong(), anyString());
        when(store.findForRecipient("ghost")).thenReturn(List.of(read));
        assertEquals(0, service.unreadCount());
        when(accounts.getUser("ghost")).thenReturn(null);
        assertThrows(IllegalArgumentException.class, service::unreadCount);
    }
}
