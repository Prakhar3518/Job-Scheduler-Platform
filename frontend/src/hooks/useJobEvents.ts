import { useEffect } from 'react';
import { Client } from '@stomp/stompjs';
import { useQueryClient } from '@tanstack/react-query';
import { tokenStorage } from '@/api/client';

/**
 * Rather than have every list view poll on its own interval, this
 * subscribes once per project to /topic/projects/{id}/jobs and invalidates
 * the relevant React Query caches on push — the WebSocket tells us
 * SOMETHING changed, React Query's cache/refetch machinery handles
 * fetching the authoritative new state. This is deliberately not "trust
 * the WebSocket payload as the new state directly" — merging partial
 * push payloads into cached list pages correctly (pagination, filters,
 * sort) is a lot more fragile than just invalidating and refetching.
 */
export function useJobEvents(projectId: number | undefined) {
  const queryClient = useQueryClient();

  useEffect(() => {
    if (!projectId) return;

    const client = new Client({
      // The backend registers this STOMP endpoint with .withSockJS() (see
      // WebSocketConfig in api-server), which expects SockJS's handshake
      // protocol at the bare /ws path. Connecting a raw WebSocket directly
      // to /ws would fail silently against that config — /ws/websocket is
      // SockJS's documented raw-transport path that bypasses its handshake
      // and speaks plain WebSocket, which is what @stomp/stompjs's plain
      // WebSocket factory needs here since we're not pulling in the
      // sockjs-client library as a dependency just for this.
      brokerURL: `${location.origin.replace('http', 'ws')}/ws/websocket`,
      connectHeaders: { Authorization: `Bearer ${tokenStorage.getAccess() ?? ''}` },
      reconnectDelay: 3000,
      onConnect: () => {
        client.subscribe(`/topic/projects/${projectId}/jobs`, () => {
          queryClient.invalidateQueries({ queryKey: ['jobs'] });
          queryClient.invalidateQueries({ queryKey: ['queue-stats'] });
        });
      },
    });

    client.activate();
    return () => {
      client.deactivate();
    };
  }, [projectId, queryClient]);
}
