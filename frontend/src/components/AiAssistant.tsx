'use client';

import { FormEvent, useEffect, useRef, useState } from 'react';
import { ApiError } from '@/lib/api';
import { useCart } from '@/lib/cart';
import { formatPrice, parseCents } from '@/lib/money';
import { streamSse } from '@/lib/sse';
import type { AiRecommendation } from '@/lib/types';

interface Props {
  onManageOptions: (dishId: number) => void;
  onToast: (message: string) => void;
}

interface AiErrorPayload {
  code?: string;
  message?: string;
}

const QUICK_PROMPTS = [
  'I want something light today',
  'A high-protein low-fat lunch',
  'Nothing I ate yesterday',
];

const MAX_QUERY_LENGTH = 500;

export default function AiAssistant({ onManageOptions, onToast }: Props) {
  const { addLine } = useCart();
  const [query, setQuery] = useState('');
  const [streaming, setStreaming] = useState(false);
  const [recommendations, setRecommendations] = useState<AiRecommendation[]>([]);
  const [error, setError] = useState('');
  const [doneCount, setDoneCount] = useState<number | null>(null);
  const controllerRef = useRef<AbortController | null>(null);

  useEffect(() => {
    return () => {
      controllerRef.current?.abort();
    };
  }, []);

  async function ask(rawQuery: string) {
    const trimmed = rawQuery.trim();
    if (!trimmed) {
      setError('Please enter what you would like to eat.');
      return;
    }
    if (trimmed.length > MAX_QUERY_LENGTH) {
      setError(`Request must be at most ${MAX_QUERY_LENGTH} characters.`);
      return;
    }

    controllerRef.current?.abort();
    const controller = new AbortController();
    controllerRef.current = controller;
    setStreaming(true);
    setError('');
    setDoneCount(null);
    setRecommendations([]);

    try {
      await streamSse(
        '/api/menu/ai/recommendations',
        { method: 'POST', body: { query: trimmed }, signal: controller.signal },
        (eventName, data) => {
          if (eventName === 'recommendation') {
            const card = data as AiRecommendation;
            if (card && typeof card.dishId === 'number') {
              setRecommendations((prev) =>
                prev.some((item) => item.dishId === card.dishId) ? prev : [...prev, card],
              );
            }
          } else if (eventName === 'done') {
            const payload = data as { count?: number };
            setDoneCount(typeof payload?.count === 'number' ? payload.count : 0);
          } else if (eventName === 'error') {
            const payload = data as AiErrorPayload;
            setError(payload?.message || 'The AI assistant is temporarily unavailable.');
          }
        },
      );
    } catch (err) {
      if (controller.signal.aborted) return;
      if (err instanceof ApiError) {
        setError(err.message);
      } else {
        setError('The AI assistant is temporarily unavailable. Please try again.');
      }
    } finally {
      if (controllerRef.current === controller) {
        controllerRef.current = null;
        setStreaming(false);
      }
    }
  }

  function handleSubmit(e: FormEvent) {
    e.preventDefault();
    void ask(query);
  }

  function handleQuickPrompt(prompt: string) {
    setQuery(prompt);
    void ask(prompt);
  }

  function handleAddToCart(dish: AiRecommendation) {
    const needsOptions = dish.optionGroups.some((group) => group.required);
    if (needsOptions) {
      onManageOptions(dish.dishId);
      return;
    }
    const result = addLine({
      dishId: dish.dishId,
      name: dish.name,
      imageUrl: dish.imageUrl,
      basePriceCents: parseCents(dish.price),
      options: [],
      quantity: 1,
    });
    if (!result.ok) {
      onToast(result.message || 'Could not add to cart.');
      return;
    }
    onToast(`${dish.name} added to cart`);
  }

  return (
    <section className="card ai-panel" aria-label="AI meal assistant">
      <div className="ai-head">
        <div>
          <h2 style={{ marginBottom: 4 }}>AI Meal Assistant</h2>
          <div className="small muted">
            Describe what you feel like eating in English. Recommendations use your preferences,
            flagged allergens, today&apos;s available dishes, and your orders from the last 7 days.
          </div>
        </div>
      </div>

      <form onSubmit={handleSubmit} className="ai-form">
        <div className="field" style={{ flex: 1, marginBottom: 0 }}>
          <label htmlFor="ai-query">What would you like to eat today?</label>
          <input
            id="ai-query"
            className="input"
            placeholder="e.g. Something light and not spicy for lunch"
            maxLength={MAX_QUERY_LENGTH}
            value={query}
            onChange={(e) => setQuery(e.target.value.slice(0, MAX_QUERY_LENGTH))}
            disabled={streaming}
          />
          <span className="small muted">
            {query.length}/{MAX_QUERY_LENGTH}
          </span>
        </div>
        <button type="submit" className="btn" disabled={streaming || !query.trim()}>
          {streaming ? 'Thinking...' : 'Ask AI'}
        </button>
      </form>

      <div className="chips" style={{ marginTop: 10 }}>
        {QUICK_PROMPTS.map((prompt) => (
          <button
            key={prompt}
            type="button"
            className="chip"
            disabled={streaming}
            onClick={() => handleQuickPrompt(prompt)}
          >
            {prompt}
          </button>
        ))}
      </div>

      {error && (
        <div className="banner banner-danger" style={{ marginTop: 14, marginBottom: 0 }}>
          {error}
        </div>
      )}

      {doneCount !== null && !error && (
        <div className="small muted" style={{ marginTop: 12 }}>
          {doneCount === 0
            ? 'No matching dishes were found. Try describing your meal differently.'
            : `${doneCount} recommendation(s) ready for you.`}
        </div>
      )}

      {recommendations.length > 0 && (
        <div className="ai-grid" aria-live="polite">
          {recommendations.map((dish) => (
            <article className="ai-card" key={dish.dishId}>
              <img className="ai-card-image" src={dish.imageUrl} alt={dish.name} />
              <div className="ai-card-body">
                <div className="dish-title-row">
                  <span className="dish-name">{dish.name}</span>
                  <span className="dish-price">{formatPrice(dish.price)}</span>
                </div>
                <div className="chips" style={{ gap: 6 }}>
                  <span className="badge badge-green">{dish.category}</span>
                  {dish.soldOut ? (
                    <span className="badge badge-red">Sold out</span>
                  ) : dish.lowStock ? (
                    <span className="badge badge-orange">
                      Low stock &middot; {dish.remainingStock} left
                    </span>
                  ) : (
                    <span className="badge badge-grey">{dish.remainingStock} left</span>
                  )}
                </div>
                <div className="recommend-reason">{dish.reason}</div>
                <div className="small muted">{dish.description}</div>
                <button
                  type="button"
                  className="btn btn-small"
                  style={{ marginTop: 'auto', alignSelf: 'flex-start' }}
                  disabled={dish.soldOut || dish.remainingStock <= 0}
                  onClick={() => handleAddToCart(dish)}
                >
                  {dish.soldOut
                    ? 'Sold out'
                    : dish.optionGroups.some((group) => group.required)
                      ? 'Choose options & add'
                      : 'Add to cart'}
                </button>
              </div>
            </article>
          ))}
        </div>
      )}
    </section>
  );
}
