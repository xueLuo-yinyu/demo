'use client';

import { FormEvent, useEffect, useState } from 'react';
import AppHeader from '@/components/AppHeader';
import RequireRole from '@/components/RequireRole';
import { api } from '@/lib/api';
import { ALLERGENS, CATEGORIES, FLAVOR_PREFERENCES, SPICE_LEVELS } from '@/lib/constants';
import { parseCents } from '@/lib/money';
import type { Preference, PreferenceRequest } from '@/lib/types';

function SettingsContent() {
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [allergens, setAllergens] = useState<string[]>([]);
  const [cuisines, setCuisines] = useState<string[]>([]);
  const [spice, setSpice] = useState('');
  const [flavor, setFlavor] = useState('');
  const [budgetMin, setBudgetMin] = useState('');
  const [budgetMax, setBudgetMax] = useState('');
  const [recommendEnabled, setRecommendEnabled] = useState(false);

  useEffect(() => {
    api
      .get<Preference>('/api/preferences')
      .then((pref) => {
        setAllergens(pref.allergens || []);
        setCuisines(pref.preferredCuisines || []);
        setSpice(pref.spicePreference || '');
        setFlavor(pref.flavorPreference || '');
        setBudgetMin(pref.budgetMin || '');
        setBudgetMax(pref.budgetMax || '');
        setRecommendEnabled(pref.recommendEnabled);
      })
      .catch((err) => setError(err instanceof Error ? err.message : 'Failed to load preferences.'))
      .finally(() => setLoading(false));
  }, []);

  function toggle(list: string[], value: string, setter: (next: string[]) => void) {
    setter(list.includes(value) ? list.filter((v) => v !== value) : [...list, value]);
  }

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setError('');
    setSuccess('');
    const minCents = budgetMin.trim() === '' ? null : parseCents(budgetMin.trim());
    const maxCents = budgetMax.trim() === '' ? null : parseCents(budgetMax.trim());
    if ((budgetMin.trim() !== '' && (Number.isNaN(minCents) || (minCents as number) < 0)) ||
        (budgetMax.trim() !== '' && (Number.isNaN(maxCents) || (maxCents as number) < 0))) {
      setError('Budget amounts must be valid non-negative numbers.');
      return;
    }
    if (minCents !== null && maxCents !== null && minCents > maxCents) {
      setError('Minimum budget cannot exceed maximum budget.');
      return;
    }
    const body: PreferenceRequest = {
      allergens,
      preferredCuisines: cuisines,
      spicePreference: spice || null,
      flavorPreference: flavor || null,
      budgetMin: minCents === null ? null : minCents / 100,
      budgetMax: maxCents === null ? null : maxCents / 100,
      recommendEnabled,
    };
    setSaving(true);
    try {
      await api.put<Preference>('/api/preferences', body);
      setSuccess('Your dietary preferences have been saved.');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to save preferences.');
    } finally {
      setSaving(false);
    }
  }

  return (
    <>
      <AppHeader />
      <div className="container" style={{ maxWidth: 820 }}>
        <h1>Dietary Preferences</h1>
        <p className="muted">
          Tell us what you like and what to watch out for. We use this to personalize recommendations
          and warn you about allergens.
        </p>
        {error && <div className="banner banner-danger">{error}</div>}
        {success && <div className="banner banner-info">{success}</div>}
        {loading ? (
          <div className="card">Loading preferences...</div>
        ) : (
          <form className="card" onSubmit={handleSubmit}>
            <h3>Allergens to flag</h3>
            <p className="small muted">
              When you add a dish containing a flagged allergen, we will ask you to confirm before
              adding it to your cart.
            </p>
            <div className="filter-chips" style={{ marginBottom: 18 }}>
              {ALLERGENS.map((a) => (
                <button
                  key={a}
                  type="button"
                  className={`chip ${allergens.includes(a) ? 'active' : ''}`}
                  onClick={() => toggle(allergens, a, setAllergens)}
                >
                  {a}
                </button>
              ))}
            </div>

            <h3>Preferred cuisines</h3>
            <p className="small muted">Preferred cuisines are shown first when recommendations are on.</p>
            <div className="filter-chips" style={{ marginBottom: 18 }}>
              {CATEGORIES.map((c) => (
                <button
                  key={c}
                  type="button"
                  className={`chip ${cuisines.includes(c) ? 'active' : ''}`}
                  onClick={() => toggle(cuisines, c, setCuisines)}
                >
                  {c}
                </button>
              ))}
            </div>

            <div className="form-row">
              <div className="field">
                <label htmlFor="spice">Spice preference</label>
                <select
                  id="spice"
                  className="select"
                  value={spice}
                  onChange={(e) => setSpice(e.target.value)}
                >
                  <option value="">No preference</option>
                  {SPICE_LEVELS.map((s) => (
                    <option key={s} value={s}>
                      {s}
                    </option>
                  ))}
                </select>
              </div>
              <div className="field">
                <label htmlFor="flavor">Flavor preference</label>
                <select
                  id="flavor"
                  className="select"
                  value={flavor}
                  onChange={(e) => setFlavor(e.target.value)}
                >
                  <option value="">No preference</option>
                  {FLAVOR_PREFERENCES.map((f) => (
                    <option key={f} value={f}>
                      {f}
                    </option>
                  ))}
                </select>
              </div>
            </div>

            <div className="form-row">
              <div className="field">
                <label htmlFor="budgetMin">Single-meal budget minimum (¥)</label>
                <input
                  id="budgetMin"
                  className="input"
                  type="number"
                  min="0"
                  step="0.01"
                  placeholder="e.g. 15.00"
                  value={budgetMin}
                  onChange={(e) => setBudgetMin(e.target.value)}
                />
              </div>
              <div className="field">
                <label htmlFor="budgetMax">Single-meal budget maximum (¥)</label>
                <input
                  id="budgetMax"
                  className="input"
                  type="number"
                  min="0"
                  step="0.01"
                  placeholder="e.g. 30.00"
                  value={budgetMax}
                  onChange={(e) => setBudgetMax(e.target.value)}
                />
              </div>
            </div>

            <label
              className="option-row"
              style={{ marginBottom: 18, fontWeight: 600 }}
            >
              <input
                type="checkbox"
                checked={recommendEnabled}
                onChange={(e) => setRecommendEnabled(e.target.checked)}
              />
              Enable &quot;Recommended for Me&quot; by default on the menu
            </label>

            <button className="btn" type="submit" disabled={saving}>
              {saving ? 'Saving...' : 'Save Preferences'}
            </button>
          </form>
        )}
      </div>
    </>
  );
}

export default function SettingsPage() {
  return (
    <RequireRole role="EMPLOYEE">
      <SettingsContent />
    </RequireRole>
  );
}
