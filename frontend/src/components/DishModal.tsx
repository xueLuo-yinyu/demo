'use client';

import { useEffect, useMemo, useState } from 'react';
import { api } from '@/lib/api';
import { useCart } from '@/lib/cart';
import { MAX_PORTIONS } from '@/lib/constants';
import { formatCents, parseCents } from '@/lib/money';
import type { DishDetail, OptionGroup } from '@/lib/types';

interface Props {
  dishId: number;
  flaggedAllergens: string[];
  onClose: () => void;
  onToast: (message: string) => void;
}

export default function DishModal({ dishId, flaggedAllergens, onClose, onToast }: Props) {
  const { addLine, totalPortions } = useCart();
  const [detail, setDetail] = useState<DishDetail | null>(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [selected, setSelected] = useState<Record<number, number[]>>({});
  const [quantity, setQuantity] = useState(1);
  const [formError, setFormError] = useState('');
  const [pendingAllergens, setPendingAllergens] = useState<string[] | null>(null);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setLoadError('');
    api
      .get<DishDetail>(`/api/menu/dishes/${dishId}`)
      .then((data) => {
        if (!active) return;
        setDetail(data);
        const defaults: Record<number, number[]> = {};
        for (const group of data.optionGroups) {
          const first = group.options[0];
          if (group.required && first) {
            defaults[group.id] = [first.id];
          } else {
            defaults[group.id] = [];
          }
        }
        setSelected(defaults);
      })
      .catch((err) => {
        if (!active) return;
        setLoadError(err instanceof Error ? err.message : 'Failed to load dish details.');
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [dishId]);

  const matchedAllergens = useMemo(() => {
    if (!detail) return [];
    const flagged = new Set(flaggedAllergens.map((a) => a.toLowerCase()));
    return detail.allergens.filter((a) => flagged.has(a.toLowerCase()));
  }, [detail, flaggedAllergens]);

  function toggleOption(group: OptionGroup, optionId: number, checked: boolean) {
    setFormError('');
    setSelected((prev) => {
      const current = prev[group.id] || [];
      if (group.required) {
        return { ...prev, [group.id]: [optionId] };
      }
      if (checked) {
        return { ...prev, [group.id]: [...current, optionId] };
      }
      return { ...prev, [group.id]: current.filter((id) => id !== optionId) };
    });
  }

  if (loading) {
    return (
      <div className="modal-backdrop" onClick={onClose}>
        <div className="modal" onClick={(e) => e.stopPropagation()}>
          <div className="modal-body" style={{ paddingTop: 24 }}>
            Loading dish details...
          </div>
        </div>
      </div>
    );
  }

  if (loadError || !detail) {
    return (
      <div className="modal-backdrop" onClick={onClose}>
        <div className="modal modal-sm" onClick={(e) => e.stopPropagation()}>
          <div className="modal-body" style={{ paddingTop: 24 }}>
            <div className="banner banner-danger">{loadError || 'Dish not found.'}</div>
            <button className="btn btn-secondary btn-block" onClick={onClose}>
              Close
            </button>
          </div>
        </div>
      </div>
    );
  }

  const remaining = detail.remainingStock ?? 0;
  const unavailable = detail.soldOut || !detail.onShelf || remaining <= 0;
  const portionsLeft = MAX_PORTIONS - totalPortions;
  const maxQty = Math.max(0, Math.min(remaining, portionsLeft, MAX_PORTIONS));

  const selectedOptions = detail.optionGroups.flatMap((group) =>
    group.options.filter((o) => (selected[group.id] || []).includes(o.id)),
  );
  const optionsCents = selectedOptions.reduce((sum, o) => sum + parseCents(o.priceDelta), 0);
  const unitCents = parseCents(detail.price) + optionsCents;
  const totalCents = unitCents * quantity;

  function validateAndAdd() {
    setFormError('');
    for (const group of detail!.optionGroups) {
      if (group.required && (selected[group.id] || []).length === 0) {
        setFormError(`Please select a required option: ${group.name}`);
        return;
      }
    }
    if (unavailable) {
      setFormError('This dish is sold out or unavailable.');
      return;
    }
    if (portionsLeft <= 0) {
      setFormError(`An order can contain at most ${MAX_PORTIONS} meal portions. Your cart is full.`);
      return;
    }
    if (quantity > maxQty) {
      setFormError('Selected quantity exceeds available portions.');
      return;
    }
    if (matchedAllergens.length > 0) {
      setPendingAllergens(matchedAllergens);
      return;
    }
    commitAdd();
  }

  function commitAdd() {
    const result = addLine({
      dishId: detail!.id,
      name: detail!.name,
      imageUrl: detail!.imageUrl,
      basePriceCents: parseCents(detail!.price),
      options: selectedOptions.map((o) => ({
        id: o.id,
        name: o.name,
        priceDeltaCents: parseCents(o.priceDelta),
      })),
      quantity,
    });
    if (!result.ok) {
      setPendingAllergens(null);
      setFormError(result.message || 'Could not add to cart.');
      return;
    }
    setPendingAllergens(null);
    onToast(`${detail!.name} added to cart`);
    onClose();
  }

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal" onClick={(e) => e.stopPropagation()}>
        <div className="modal-header">
          <div>
            <h2 style={{ marginBottom: 4 }}>{detail.name}</h2>
            <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
              <span className="badge badge-green">{detail.category}</span>
              <span className="badge">Spice: {detail.spiceLevel}</span>
              {unavailable && <span className="badge badge-red">Sold out</span>}
              {!unavailable && remaining > 0 && remaining <= 3 && (
                <span className="badge badge-orange">Low stock</span>
              )}
            </div>
          </div>
          <button className="close-btn" onClick={onClose} aria-label="Close">
            &times;
          </button>
        </div>
        <div className="modal-body">
          {detail.imageUrl && (
            <img
              src={detail.imageUrl}
              alt={detail.name}
              className="dish-image"
              style={{ borderRadius: 10, marginBottom: 14, maxHeight: 240 }}
            />
          )}
          <p>{detail.description}</p>
          <div className="small muted" style={{ marginBottom: 12 }}>
            <div>
              <strong>Protein:</strong> {detail.protein || 'Not specified'}
            </div>
            <div>
              <strong>Spice level:</strong> {detail.spiceLevel}
            </div>
            <div>
              <strong>Allergens:</strong> {detail.allergens.length > 0 ? detail.allergens.join(', ') : 'None'}
            </div>
          </div>
          {matchedAllergens.length > 0 && (
            <div className="banner banner-warning">
              Contains allergen(s) you flagged: [{matchedAllergens.join(', ')}]
            </div>
          )}
          {!unavailable && remaining > 0 && remaining <= 3 && (
            <div className="banner banner-warning">
              Low stock: only {remaining} portion(s) left today.
            </div>
          )}

          {detail.optionGroups.map((group) => (
            <div className="option-group" key={group.id}>
              <div className="option-group-title">
                {group.name}
                <span className={`badge ${group.required ? 'badge-orange' : 'badge-grey'}`}>
                  {group.required ? 'Required' : 'Optional'}
                </span>
                {!group.required && <span className="small muted">Select any that apply</span>}
              </div>
              {group.options.map((option) => {
                const checked = (selected[group.id] || []).includes(option.id);
                const delta = parseCents(option.priceDelta);
                return (
                  <label className="option-row" key={option.id}>
                    <input
                      type={group.required ? 'radio' : 'checkbox'}
                      name={`group-${group.id}`}
                      checked={checked}
                      onChange={(e) => toggleOption(group, option.id, e.target.checked)}
                    />
                    <span>{option.name}</span>
                    {delta > 0 && <span className="muted small">+{formatCents(delta)}</span>}
                  </label>
                );
              })}
            </div>
          ))}

          <div className="row-between" style={{ marginTop: 14 }}>
            <div>
              <div className="small muted">Unit price</div>
              <div style={{ fontWeight: 800, fontSize: 18 }}>{formatCents(unitCents)}</div>
            </div>
            <div className="qty-control">
              <span className="small muted" style={{ marginRight: 4 }}>
                Quantity
              </span>
              <button
                type="button"
                className="qty-btn"
                onClick={() => setQuantity((q) => Math.max(1, q - 1))}
                disabled={quantity <= 1}
              >
                -
              </button>
              <span style={{ minWidth: 24, textAlign: 'center', fontWeight: 700 }}>{quantity}</span>
              <button
                type="button"
                className="qty-btn"
                onClick={() => setQuantity((q) => Math.min(maxQty || 1, q + 1))}
                disabled={quantity >= maxQty || maxQty <= 0}
              >
                +
              </button>
            </div>
          </div>
          {unavailable ? (
            <div className="banner banner-danger" style={{ marginTop: 12, marginBottom: 0 }}>
              This dish is sold out for the selected day.
            </div>
          ) : maxQty <= 0 ? (
            <div className="banner banner-warning" style={{ marginTop: 12, marginBottom: 0 }}>
              You have reached the limit of {MAX_PORTIONS} meal portions per order.
            </div>
          ) : (
            <div
              className={`small ${remaining <= 3 ? 'low-stock-text' : 'muted'}`}
              style={{ marginTop: 8 }}
            >
              {remaining} portion(s) remaining today &middot; You can add up to {maxQty} more.
            </div>
          )}
          {formError && (
            <div className="banner banner-danger" style={{ marginTop: 12, marginBottom: 0 }}>
              {formError}
            </div>
          )}
        </div>
        <div className="modal-footer">
          <button className="btn btn-secondary" onClick={onClose}>
            Close
          </button>
          <button className="btn" onClick={validateAndAdd} disabled={unavailable || maxQty <= 0}>
            Add to cart &middot; {formatCents(totalCents)}
          </button>
        </div>

        {pendingAllergens && (
          <div className="modal-backdrop" onClick={() => setPendingAllergens(null)}>
            <div className="modal modal-sm" onClick={(e) => e.stopPropagation()}>
              <div className="modal-header">
                <h3 style={{ margin: 0 }}>Allergen reminder</h3>
                <button
                  className="close-btn"
                  onClick={() => setPendingAllergens(null)}
                  aria-label="Close"
                >
                  &times;
                </button>
              </div>
              <div className="modal-body">
                <p>
                  This dish contains an allergen you flagged: [{pendingAllergens.join(', ')}]. Add
                  anyway?
                </p>
              </div>
              <div className="modal-footer">
                <button className="btn btn-secondary" onClick={() => setPendingAllergens(null)}>
                  Cancel
                </button>
                <button className="btn" onClick={commitAdd}>
                  Add anyway
                </button>
              </div>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
