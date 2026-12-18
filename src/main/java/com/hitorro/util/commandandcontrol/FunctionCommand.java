/*
 * Copyright (c) 2006-2025 Chris Collins
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package com.hitorro.util.commandandcontrol;

import tools.jackson.databind.JsonNode;
import com.hitorro.util.commandandcontrol.ano.ArgType;
import com.hitorro.util.commandandcontrol.ano.CommandDef;
import com.hitorro.util.core.Log;
import com.hitorro.util.core.iterator.AbstractIterator;
import com.hitorro.util.core.iterator.sinks.JsonSink;
import com.hitorro.util.json.JSONUtil;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;


public class FunctionCommand extends Command {
    private Object o;
    private Method method;
    private DebugCommandArg keys[];
    private ResponseMapperInterface mapper;
    private ResponseShape responseShape;

    public FunctionCommand(Object o, Method method, CommandDef def, DebugCommandArg keys[]) {
        this.o = o;
        this.method = method;
        this.keys = keys;

        for (DebugCommandArg arg : keys) {
            if (arg != null && !arg.isHidden()) {
                m_args.add(arg);
            }
        }
        this.commandDef = def;
        try {
            mapper = (ResponseMapperInterface) def.resultMapper().newInstance();
            // allow initialization of any response shape
            Command.initRequiredResponses(mapper);
            responseShape = mapper.getResponseShape().getCopy();
            responseShape.setTransaction(def.command());
        } catch (InstantiationException e) {
            Log.commands.fatal("Unable to get response mapping function for %s %s %e", def, e, e);
        } catch (IllegalAccessException e) {
            Log.commands.fatal("Unable to get response mapping function for %s %s %e", def, e, e);
        }
    }

    public boolean getStandardInit() {
        return false;
    }

    @Override
    public boolean execute(final String rawValue, final JsonNode jvs, final Response response, final CommandSession session, RestOperations operation) throws Exception {
        Object result;
        Object argsArray[] = new Object[keys.length];
        boolean writeResponse = true;
        for (int i = 0; i < keys.length; i++) {
            ArgType ag = keys[i].getArgType();
            argsArray[i] = ag.get(rawValue, jvs, response, session, keys[i], operation);
            if (ag.surpressResponseWriting()) {
                writeResponse = false;
            }
        }
        try {
            result = method.invoke(o, argsArray);
            if (writeResponse) {
                response.setResponseShape(responseShape);
                if (result == null) {
                    // nothing to write
                } else if (result instanceof Iterator) {
                    processIterator(response, (Iterator) result);
                } else if (result instanceof List) {
                    processList(response, (List) result);
                } else if (result.getClass().isArray()) {
                    processArray(response, (Object[]) result);
                } else if (result instanceof Map) {
                    processMap(response, (Map) result);
                } else if (result instanceof RedirectHttp) {
                    RedirectHttp r = (RedirectHttp) result;
                    response.getHttpResponse().sendRedirect(r.getPath());
                    return true;
                } else {
                    mapper.mapResponse(response, result);
                }
            }
            response.end();
            return true;
        } catch (IllegalAccessException e) {
            writeJsonError(response, JSONUtil.addCallstackChain(e));
            return false;
        } catch (InvocationTargetException e) {
            writeJsonError(response, JSONUtil.addCallstackChain(e));
            return false;
        }
        //this.writeSuccess(response, "Success: %s", result);
        // return true;
    }

    private void writeJsonError(final Response response, final JsonNode jsonNode) throws IOException {
        if (response == null || response.getHttpResponse() == null) {
            // not an HTTP request (a startup script, the terminal, a Spring Boot app's command runner):
            // report the failure through the log and the response instead of failing with an NPE (HITORRO-108)
            String command = commandDef != null ? commandDef.command() : String.valueOf(method);
            JsonNode message = jsonNode != null ? jsonNode.get("message") : null;
            String error = "Command " + command + " failed: " + (message != null ? message.asString() : String.valueOf(jsonNode));
            if (response != null) {
                response.addInfo(InfoLevel.Error, error);
                Log.commands.debug("%s %s", error, jsonNode);
            } else {
                Log.commands.error("%s %s", error, jsonNode);
            }
            return;
        }
        response.getHttpResponse().setContentType("application/json");
        JsonSink sink = new JsonSink(response.getHttpResponse().getOutputStream());
        sink.add(jsonNode);
        sink.close();
    }

    private void processMap(final Response response, final Map result) {
        Map<Object, Object> map = result;
        Set<Map.Entry<Object, Object>> set = map.entrySet();
        Iterator<Map.Entry<Object, Object>> iter = set.iterator();
        while (iter.hasNext()) {
            mapper.mapResponse(response, iter.next());
        }
    }

    private void processJson(final Response response, final JsonNode result) {
        mapper.mapResponse(response, result);
    }


    private void processArray(final Response response, final Object[] result) {
        Object arr[] = result;
        for (Object o : arr) {
            mapper.mapResponse(response, o);
        }
    }

    private void processList(final Response response, final List result) {
        List list = result;
        for (Object o : list) {
            mapper.mapResponse(response, o);
        }
    }

    private void processIterator(final Response response, final Iterator result) {
        Iterator iter = result;
        while (iter.hasNext()) {
            mapper.mapResponse(response, iter.next());
        }
        try {
            if (iter instanceof AbstractIterator) {
                ((AbstractIterator) iter).close(iter);
            }
        } catch (Exception e) {
            Log.iterator.error("Unable to close iterator %s %e", e, e);
        }
    }
}
