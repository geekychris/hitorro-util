package com.hitorro.util.commandandcontrol;

import com.hitorro.util.cmdline.BaseCommandLine;
import com.hitorro.util.commandandcontrol.ano.CommandDef;
import com.hitorro.util.commandandcontrol.basiccommands.BasicCommands;
import com.hitorro.util.commandandcontrol.responsemappings.KeyValuePairMapping;
import com.hitorro.util.core.GenericKeyValue;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * HITORRO-108: a Spring Boot app runs basicservice.scr ({@code env.uptime}) at startup with no command-line
 * object and no HTTP response. env.uptime threw, and FunctionCommand.writeJsonError then failed with an NPE
 * on {@code getHttpResponse().setContentType(...)}.
 */
class CommandWithoutHttpResponseTest {

    /** A response with no HTTP response behind it, like the one a startup script runs with. */
    static class CapturingResponse extends Response {
        final List<String> infos = new ArrayList<>();
        final List<Object[]> rows = new ArrayList<>();

        public void addBannerRow(String row) {
        }

        public void addRow(Object... elements) {
            rows.add(elements);
        }

        public void addRowArray(Object[] elements) {
            rows.add(elements);
        }

        public void addInfo(InfoLevel level, String info) {
            infos.add(level + " " + info);
        }

        public void addStatusUpdateMessage(String info, int percentComplete) {
        }

        public void end() {
        }
    }

    @CommandDef(command = "test.fails", description = "always fails", resultMapper = KeyValuePairMapping.class)
    public static List<GenericKeyValue> fails() {
        throw new IllegalStateException("boom");
    }

    @Test
    void aFailingCommandWithNoHttpResponseReportsTheErrorInsteadOfAnNpe() throws Exception {
        Method m = CommandWithoutHttpResponseTest.class.getMethod("fails");
        FunctionCommand cmd = new FunctionCommand(null, m, m.getAnnotation(CommandDef.class), new DebugCommandArg[0]);
        CapturingResponse response = new CapturingResponse();

        boolean ok = cmd.execute("", null, response, null, null);

        assertFalse(ok, "the command failed");
        assertEquals(List.of("Error Command test.fails failed: boom"), response.infos,
                "the failure is reported on the response");
    }

    @Test
    void uptimeWithNoCommandLineFallsBackToTheJvmStartTime() {
        BaseCommandLine old = BaseCommandLine.getCommandLine();
        BaseCommandLine.setCommandLine(null);
        try {
            List<GenericKeyValue> rows = BasicCommands.uptime();
            assertEquals(2, rows.size());
            assertEquals("Start", rows.get(0).getKey());
        } finally {
            BaseCommandLine.setCommandLine(old);
        }
    }

    @Test
    void uptimeRunsAsACommandWithNoCommandLineAndNoHttpResponse() throws Exception {
        BaseCommandLine old = BaseCommandLine.getCommandLine();
        BaseCommandLine.setCommandLine(null);
        try {
            Method m = BasicCommands.class.getMethod("uptime");
            FunctionCommand cmd = new FunctionCommand(null, m, m.getAnnotation(CommandDef.class), new DebugCommandArg[0]);
            CapturingResponse response = new CapturingResponse();
            assertTrue(cmd.execute("", null, response, null, null));
            assertTrue(response.infos.isEmpty(), "no error reported: " + response.infos);
        } finally {
            BaseCommandLine.setCommandLine(old);
        }
    }

    @Test
    void anUnknownScriptCommandIsReportedNotJustAListOfCommands() throws Exception {
        CapturingResponse response = new CapturingResponse();
        new CommandSession().executeRawCommandAux("env.time", null, response, "");
        assertTrue(response.infos.contains("Warn Unknown command: env.time"), "reported: " + response.infos);
    }
}
