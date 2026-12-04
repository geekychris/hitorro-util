package com.hitorro.util.commandandcontrol;

import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;

class SshListenerTest {

    @Test
    void sshServerIsDisabledByDefault() {
        // Fresh checkout, no ssh.* configuration: no SSH command server may be started.
        assertFalse(new SshListener().isEnabled(),
                "ssh.enabled must default to false (command server exposed on 2222 with admin/admin)");
    }
}
