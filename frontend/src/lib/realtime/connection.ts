import { Client, type StompSubscription } from "@stomp/stompjs";
import { API_URL, refreshSession } from "@/lib/api/client";
import { useAuthStore } from "@/lib/auth/store";
import { parseRealtimeEvent, type RealtimeEvent } from "./events";

type Listener = (event: RealtimeEvent) => void;
type TopicListener = (body: unknown) => void;

/** ws(s)://host/ws for an http(s) API URL: the gateway forwards /ws to chat-service's hub. */
export function websocketUrl(apiUrl: string): string {
  return `${apiUrl.replace(/^http/, "ws").replace(/\/+$/, "")}/ws`;
}

/** An access token valid for at least another 30 seconds, refreshing the session if needed. */
async function freshToken(): Promise<{ token: string; expiresAt: number } | null> {
  let { accessToken, expiresAt } = useAuthStore.getState();
  if (!accessToken || !expiresAt || expiresAt - Date.now() < 30_000) {
    if (!(await refreshSession())) return null;
    ({ accessToken, expiresAt } = useAuthStore.getState());
  }
  return accessToken && expiresAt ? { token: accessToken, expiresAt } : null;
}

/**
 * The one WebSocket per signed-in browser tab: STOMP to the hub, authenticated on CONNECT
 * with the access token, reconnecting on its own. Pushes are hints, never the only copy:
 * after every (re)connect, listeners reload from the API what they might have missed.
 */
class RealtimeConnection {
  private client: Client | null = null;
  private userId: string | null = null;
  private tokenExpiresAt = 0;
  private readonly listeners = new Set<Listener>();
  private readonly connectListeners = new Set<() => void>();
  /** Public topics (an auction's bids) and who on this page is listening to each. */
  private readonly topics = new Map<string, Set<TopicListener>>();
  private readonly topicSubscriptions = new Map<string, StompSubscription>();

  start(userId: string) {
    if (this.client && this.userId === userId) return;
    this.stop();
    this.userId = userId;
    const client = new Client({
      brokerURL: websocketUrl(API_URL),
      reconnectDelay: 3_000,
      heartbeatIncoming: 20_000,
      heartbeatOutgoing: 20_000,
      beforeConnect: async () => {
        const session = await freshToken();
        if (!session) {
          await client.deactivate();
          return;
        }
        client.connectHeaders = { Authorization: `Bearer ${session.token}` };
        this.tokenExpiresAt = session.expiresAt;
      },
      onConnect: () => {
        client.subscribe("/user/queue/events", (frame) => {
          const event = parseRealtimeEvent(frame.body);
          if (event) this.listeners.forEach((listener) => listener(event));
        });
        // Subscriptions do not survive a reconnect: take out the topics again.
        this.topicSubscriptions.clear();
        this.topics.forEach((_, destination) => this.subscribeTopic(destination));
        this.connectListeners.forEach((listener) => listener());
      },
    });
    this.client = client;
    client.activate();
  }

  stop() {
    const client = this.client;
    this.client = null;
    this.userId = null;
    this.topicSubscriptions.clear();
    void client?.deactivate();
  }

  /**
   * Listens to a public topic, e.g. /topic/auctions/{id}. Several components may listen to the
   * same one; the hub sees one subscription, dropped when the last listener leaves.
   */
  subscribe(destination: string, listener: TopicListener): () => void {
    const listeners = this.topics.get(destination) ?? new Set<TopicListener>();
    listeners.add(listener);
    this.topics.set(destination, listeners);
    if (this.client?.connected && !this.topicSubscriptions.has(destination)) this.subscribeTopic(destination);
    return () => {
      listeners.delete(listener);
      if (listeners.size > 0) return;
      this.topics.delete(destination);
      const subscription = this.topicSubscriptions.get(destination);
      this.topicSubscriptions.delete(destination);
      if (this.client?.connected) subscription?.unsubscribe();
    };
  }

  private subscribeTopic(destination: string) {
    const client = this.client;
    if (!client?.connected) return;
    this.topicSubscriptions.set(destination, client.subscribe(destination, (frame) => {
      let body: unknown;
      try {
        body = JSON.parse(frame.body);
      } catch {
        return;
      }
      this.topics.get(destination)?.forEach((listener) => listener(body));
    }));
  }

  on(listener: Listener): () => void {
    this.listeners.add(listener);
    return () => this.listeners.delete(listener);
  }

  /** Called after each successful (re)connect. */
  onConnect(listener: () => void): () => void {
    this.connectListeners.add(listener);
    return () => this.connectListeners.delete(listener);
  }

  /** Best effort (typing signals): dropped while disconnected. */
  publish(destination: string, body: unknown) {
    const client = this.client;
    if (!client?.connected) return;
    if (Date.now() > this.tokenExpiresAt) {
      // The hub would refuse frames on an expired token; reconnect with a fresh one.
      void client.deactivate().then(() => {
        if (this.client === client) client.activate();
      });
      return;
    }
    client.publish({ destination, body: JSON.stringify(body), headers: { "content-type": "application/json" } });
  }
}

export const realtime = new RealtimeConnection();
