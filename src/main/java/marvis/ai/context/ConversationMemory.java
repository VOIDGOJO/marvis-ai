package marvis.ai.context;

import marvis.ai.Msg;
import java.util.ArrayList;
import java.util.List;

public class ConversationMemory {
    private final List<Msg> msgs = new ArrayList<>();
    public synchronized void add(String role, String text) {
        msgs.add(new Msg(role, text));
        while (msgs.size() > 12) msgs.remove(0);
    }
    public synchronized List<Msg> all() { return new ArrayList<>(msgs); }
    /** History where the last user message carries the (minimal) game context. */
    public synchronized List<Msg> withContext(String question, String ctx) {
        List<Msg> out = new ArrayList<>(msgs);
        for (int i = out.size() - 1; i >= 0; i--)
            if (out.get(i).role().equals("user")) { out.set(i, new Msg("user", question + "\n\n[Live game data]\n" + ctx)); break; }
        return out;
    }
    public synchronized void clear() { msgs.clear(); }
}
