package com.hitorro.util.commandandcontrol;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SshListenerTest {

    @Test
    void sshServerIsDisabledByDefault() {
        // Fresh checkout, no ssh.* configuration: no SSH command server may be started.
        assertFalse(SshListener.Enabled.apply(),
                "ssh.enabled must default to false (command server exposed on 2222 with admin/admin)");
    }

    @Test
    void defaultConfigCreatesDisabledListener() {
        assertFalse(new SshListener().isEnabled());
    }

    @Test
    void unsafeCredentialsAreRefused() {
        assertThrows(IllegalStateException.class, () -> SshListener.validateCredentials("admin", "admin"));
        assertThrows(IllegalStateException.class, () -> SshListener.validateCredentials("admin", ""));
        assertThrows(IllegalStateException.class, () -> SshListener.validateCredentials("", "x"));
        assertThrows(IllegalStateException.class, () -> SshListener.validateCredentials(null, null));
        assertDoesNotThrow(() -> SshListener.validateCredentials("admin", "s3cret-value"));
    }

    @Test
    void bindsToLoopbackByDefault() {
        assertEquals("127.0.0.1", SshListener.BindAddress.apply());
    }
}
