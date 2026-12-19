'use client';

import { ApiError, getToken, setToken } from './api';

export interface SseOptions {
  method?: string;
  body?: unknown;
  signal?: AbortSignal;
}

interface ResultEnvelope {
  code?: string;
  success?: boolean;
  msg?: string;
  data?: unknown;
}

export async function streamSse(
  path: string,
  options: SseOptions,
  onEvent: (eventName: string, data: unknown) => void,
): Promise<void> {
  const headers = new Headers();
  const hasBody = options.body !== undefined;
  if (hasBody) {
    headers.set('Content-Type', 'application/json');
  }
  headers.set('Accept', 'text/event-stream');
  const token = getToken();
  if (token) {
    headers.set('Authorization', `Bearer ${token}`);
  }

  let response: Response;
  try {
    response = await fetch(path, {
      method: options.method ?? (hasBody ? 'POST' : 'GET'),
      headers,
      body: hasBody ? JSON.stringify(options.body) : undefined,
      cache: 'no-store',
      signal: options.signal,
    });
  } catch (err) {
    if (options.signal?.aborted) throw err;
    throw new ApiError('Network error. Please check that the server is running.', 0, 'NETWORK_ERROR');
  }

  if (!response.ok) {
    let body: ResultEnvelope | null = null;
    try {
      body = (await response.json()) as ResultEnvelope;
    } catch {
      body = null;
    }
    if (response.status === 401) {
      setToken(null);
    }
    throw new ApiError(
      body?.msg || `Request failed (${response.status})`,
      response.status,
      body?.code || String(response.status),
      body?.data ?? null,
    );
  }

  if (!response.body) {
    throw new ApiError('Streaming is not supported in this browser.', 0, 'STREAM_UNAVAILABLE');
  }

  const reader = response.body.getReader();
  const decoder = new TextDecoder();
  let buffer = '';

  const handleFrame = (frame: string) => {
    let eventName = 'message';
    const dataLines: string[] = [];
    for (const rawLine of frame.split(/\r?\n/)) {
      if (!rawLine || rawLine.startsWith(':')) continue;
      const colon = rawLine.indexOf(':');
      const field = colon === -1 ? rawLine : rawLine.slice(0, colon);
      let value = colon === -1 ? '' : rawLine.slice(colon + 1);
      if (value.startsWith(' ')) value = value.slice(1);
      if (field === 'event') {
        eventName = value || 'message';
      } else if (field === 'data') {
        dataLines.push(value);
      }
    }
    if (dataLines.length === 0) return;
    const text = dataLines.join('\n');
    let data: unknown = text;
    try {
      data = JSON.parse(text);
    } catch {
      data = text;
    }
    onEvent(eventName, data);
  };

  try {
    while (true) {
      const { done, value } = await reader.read();
      if (done) break;
      buffer += decoder.decode(value, { stream: true });
      while (true) {
        const match = /\r?\n\r?\n/.exec(buffer);
        if (!match || match.index === undefined) break;
        const frame = buffer.slice(0, match.index);
        buffer = buffer.slice(match.index + match[0].length);
        handleFrame(frame);
      }
    }
    buffer += decoder.decode();
    if (buffer.trim()) {
      handleFrame(buffer);
    }
  } catch (err) {
    try {
      await reader.cancel();
    } catch {
      // stream already closed
    }
    if (options.signal?.aborted) throw err;
    if (err instanceof ApiError) throw err;
    throw new ApiError('Connection interrupted. Please try again.', 0, 'STREAM_ERROR');
  } finally {
    reader.releaseLock();
  }
}
