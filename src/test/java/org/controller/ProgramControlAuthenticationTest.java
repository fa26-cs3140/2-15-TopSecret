package org.controller;

import org.junit.jupiter.api.Test;
import org.managers.*;
import org.model.UserAccount;
import org.view.AgencyInterface;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProgramControlAuthenticationTest {
    private final UserAccountManager accounts = mock(UserAccountManager.class);
    private final AuditLogManager audit = mock(AuditLogManager.class);
    private final AgencyInterface ui = mock(AgencyInterface.class);
    private final ProgramControl control = new ProgramControl(mock(FileHandler.class), mock(BriefManager.class),
            mock(AgentManager.class), mock(FacilityManager.class), audit, accounts, mock(MissionManager.class));

    @Test
    void firstAccountStillBootstrapsItsOwnAdminPassword() {
        var admin = new UserAccount("Admin", true);
        when(ui.userCreationPrompt()).thenReturn(new String[]{"Admin", "OwnSecret1"});
        when(accounts.createFirstUser("Admin", "OwnSecret1")).thenReturn(admin);
        assertTrue(control.authenticate(ui));
        verify(ui).setUser(admin);
        verify(accounts, never()).setInitialPassword(any(), any());
    }

    @Test
    void pendingAccountSetsItsOwnPasswordBeforeAuthenticationAndLoginAudit() {
        var user = new UserAccount("Ghost", false);
        when(accounts.hasUsers()).thenReturn(true);
        when(ui.userSelectionPrompt()).thenReturn(new String[]{"Ghost", "OwnSecret1"});
        when(accounts.getUser("Ghost")).thenReturn(user);
        when(accounts.setInitialPassword("Ghost", "OwnSecret1")).thenReturn(true);
        when(accounts.verifyLogin("Ghost", "OwnSecret1")).thenReturn(true);
        assertTrue(control.authenticate(ui));
        var order = inOrder(accounts, ui, audit);
        order.verify(accounts).setInitialPassword("Ghost", "OwnSecret1");
        order.verify(accounts).verifyLogin("Ghost", "OwnSecret1");
        order.verify(ui).setUser(user);
        order.verify(audit).log("Ghost", "LOGIN", "LOGIN", "x");
    }

    @Test
    void failedPasswordSetupCannotCreateAnAuthenticatedSession() {
        when(accounts.hasUsers()).thenReturn(true);
        when(accounts.getUser("Ghost")).thenReturn(new UserAccount("Ghost", false));
        when(ui.userSelectionPrompt()).thenReturn(new String[]{"Ghost", "OwnSecret1"}, null);
        assertFalse(control.authenticate(ui));
        verify(accounts, never()).verifyLogin(any(), any());
        verify(ui, never()).setUser(any());
        verifyNoInteractions(audit);
        verify(ui).message(contains("Unable to set the initial password"));
    }

    @Test
    void existingAccountAuthenticatesWithoutResettingItsPassword() {
        var user = new UserAccount("Ghost", false);
        when(accounts.hasUsers()).thenReturn(true);
        when(accounts.getUser("Ghost")).thenReturn(user);
        when(accounts.passwordExists("Ghost")).thenReturn(true);
        when(accounts.verifyLogin("Ghost", "OwnSecret1")).thenReturn(true);
        when(ui.userSelectionPrompt()).thenReturn(new String[]{"Ghost", "OwnSecret1"});
        assertTrue(control.authenticate(ui));
        verify(accounts, never()).setInitialPassword(any(), any());
        verify(ui).setUser(user);
    }

    @Test
    void unknownUsernameIsNotProvisionedAndBadCredentialsCanBeCancelled() {
        when(accounts.hasUsers()).thenReturn(true);
        when(ui.userSelectionPrompt()).thenReturn(new String[]{"unknown", "Guess1"}, null);
        assertFalse(control.authenticate(ui));
        verify(accounts, never()).setInitialPassword(any(), any());
        verify(accounts, never()).createUser(any(), anyBoolean());
        verify(ui).message("Invalid account information.");
        verifyNoInteractions(audit);
    }

    @Test
    void deletedAccountCannotLoginAfterItsPasswordWasVerified() {
        var user = new UserAccount("Ghost", false);
        when(accounts.hasUsers()).thenReturn(true);
        when(accounts.getUser("Ghost")).thenReturn(user, (UserAccount) null);
        when(accounts.passwordExists("Ghost")).thenReturn(true);
        when(accounts.verifyLogin("Ghost", "OwnSecret1")).thenReturn(true);
        when(ui.userSelectionPrompt()).thenReturn(new String[]{"Ghost", "OwnSecret1"}, null);
        assertFalse(control.authenticate(ui));
        verify(ui, never()).setUser(any());
        verifyNoInteractions(audit);
    }

    @Test
    void endOfInputAndStorageFailuresEndAuthenticationCleanly() {
        when(accounts.hasUsers()).thenReturn(true);
        when(ui.userSelectionPrompt()).thenThrow(new java.util.NoSuchElementException());
        assertFalse(control.authenticate(ui));
        reset(accounts, ui);
        when(accounts.hasUsers()).thenThrow(new IllegalStateException("Storage unavailable"));
        assertFalse(control.authenticate(ui));
        verify(ui).message("Unable to sign in: Storage unavailable");
    }
}
