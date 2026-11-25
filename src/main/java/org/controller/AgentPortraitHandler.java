package org.controller;
import com.sun.net.httpserver.HttpExchange;
import org.managers.AgentPortraitStore;
import org.model.UserAccount;
import java.io.IOException;
import java.util.function.ToLongFunction;
/** Authenticated portrait HTTP contract. */
public final class AgentPortraitHandler {
    public AgentPortraitHandler(AppController controller, AgentPortraitStore store, ToLongFunction<UserAccount> unread) { }
    static Integer agentId(String path) { throw new UnsupportedOperationException(); }
    public void handle(HttpExchange exchange, UserAccount user) throws IOException { throw new UnsupportedOperationException(); }
}
