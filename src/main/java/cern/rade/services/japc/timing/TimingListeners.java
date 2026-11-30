package cern.rade.services.japc.timing;

import cern.accsoft.commons.domain.CernTimingDomain;
import cern.timing.client.TimingListener;
import cern.timing.client.TimingValue;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.function.Consumer;

/**
 * One timing-client listener per domain and event, shared by all clients: timing-client reads the XTIM devices on its own
 * RDA3 service, so unlike JAPC it does not share them. The listener is added for the first client and removed when the
 * last one leaves. A client that joins a running listener gets the last value at once, as a new listener would.
 */
@Component
public class TimingListeners {
    private record Key(CernTimingDomain domain, TimingEvent event) {
    }

    private final class Feed implements TimingListener<Object> {
        private final Set<Consumer<TimingValue<?>>> clients = new CopyOnWriteArraySet<>();
        private volatile TimingValue<?> last;

        @Override
        public void onValue(TimingValue<Object> value) {
            last = value;
            clients.forEach(client -> client.accept(value));
        }
    }

    private final TimingGateway timing;
    private final Map<Key, Feed> feeds = new HashMap<>();

    public TimingListeners(TimingGateway timing) {
        this.timing = timing;
    }

    /**
     * Delivers every value of the event to the client until the returned handle is run.
     *
     * @return what to run when the client leaves
     */
    public synchronized Runnable join(CernTimingDomain domain, TimingEvent event, Consumer<TimingValue<?>> client) {
        Key key = new Key(domain, event);
        Feed feed = feeds.get(key);
        if (feed == null) {
            feed = new Feed();
            feed.clients.add(client);
            timing.addListener(domain, event, feed);
            feeds.put(key, feed);
        } else {
            feed.clients.add(client);
            if (feed.last != null) {
                client.accept(feed.last);
            }
        }
        Feed joined = feed;
        return () -> leave(key, joined, client);
    }

    private synchronized void leave(Key key, Feed feed, Consumer<TimingValue<?>> client) {
        feed.clients.remove(client);
        if (feed.clients.isEmpty() && feeds.get(key) == feed) {
            feeds.remove(key);
            timing.removeListener(key.domain(), key.event(), feed);
        }
    }
}
