'use client';

import { FormEvent, useCallback, useEffect, useState } from 'react';
import { api } from '@/lib/api';
import { ALLERGENS, CATEGORIES, SPICE_LEVELS } from '@/lib/constants';
import { formatPrice } from '@/lib/money';
import type { AdminDish } from '@/lib/types';

interface OptionForm {
  name: string;
  priceDelta: string;
}

interface GroupForm {
  name: string;
  required: boolean;
  options: OptionForm[];
}

interface DishFormState {
  id: number | null;
  name: string;
  description: string;
  price: string;
  category: string;
  protein: string;
  spiceLevel: string;
  imageUrl: string;
  onShelf: boolean;
  allergens: string[];
  optionGroups: GroupForm[];
}

function emptyForm(): DishFormState {
  return {
    id: null,
    name: '',
    description: '',
    price: '',
    category: 'Chinese',
    protein: '',
    spiceLevel: 'None',
    imageUrl: '',
    onShelf: true,
    allergens: [],
    optionGroups: [],
  };
}

function fromDish(dish: AdminDish): DishFormState {
  return {
    id: dish.id,
    name: dish.name,
    description: dish.description,
    price: dish.price,
    category: dish.category,
    protein: dish.protein || '',
    spiceLevel: dish.spiceLevel,
    imageUrl: dish.imageUrl || '',
    onShelf: dish.onShelf,
    allergens: dish.allergens || [],
    optionGroups: (dish.optionGroups || []).map((g) => ({
      name: g.name,
      required: g.required,
      options: g.options.map((o) => ({ name: o.name, priceDelta: o.priceDelta })),
    })),
  };
}

export default function ConsoleDishesPage() {
  const [dishes, setDishes] = useState<AdminDish[]>([]);
  const [keyword, setKeyword] = useState('');
  const [category, setCategory] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [toast, setToast] = useState('');
  const [form, setForm] = useState<DishFormState | null>(null);
  const [formError, setFormError] = useState('');
  const [saving, setSaving] = useState(false);
  const [uploading, setUploading] = useState(false);

  const showToast = (message: string) => {
    setToast(message);
    setTimeout(() => setToast(''), 2600);
  };

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const params = new URLSearchParams();
      const kw = keyword.trim();
      if (kw) params.set('keyword', kw);
      if (category) params.set('category', category);
      const qs = params.toString();
      const data = await api.get<AdminDish[]>(`/api/admin/dishes${qs ? `?${qs}` : ''}`);
      setDishes(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load dishes.');
    } finally {
      setLoading(false);
    }
  }, [keyword, category]);

  useEffect(() => {
    const timer = setTimeout(() => {
      void load();
    }, 200);
    return () => clearTimeout(timer);
  }, [load]);

  async function toggleShelf(dish: AdminDish) {
    setError('');
    try {
      await api.patch<AdminDish>(`/api/admin/dishes/${dish.id}/shelf`, {
        onShelf: !dish.onShelf,
      });
      showToast(`${dish.name} is now ${dish.onShelf ? 'off shelf' : 'on shelf'}`);
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to update shelf status.');
    }
  }

  async function handleUpload(file: File | null) {
    if (!file || !form) return;
    setFormError('');
    setUploading(true);
    try {
      const data = await api.upload<{ url: string }>('/api/admin/dishes/upload-image', file);
      setForm({ ...form, imageUrl: data.url });
    } catch (err) {
      setFormError(err instanceof Error ? err.message : 'Image upload failed.');
    } finally {
      setUploading(false);
    }
  }

  function updateGroup(index: number, patch: Partial<GroupForm>) {
    if (!form) return;
    const groups = form.optionGroups.map((g, i) => (i === index ? { ...g, ...patch } : g));
    setForm({ ...form, optionGroups: groups });
  }

  function updateOption(groupIndex: number, optionIndex: number, patch: Partial<OptionForm>) {
    if (!form) return;
    const groups = form.optionGroups.map((g, i) => {
      if (i !== groupIndex) return g;
      return {
        ...g,
        options: g.options.map((o, j) => (j === optionIndex ? { ...o, ...patch } : o)),
      };
    });
    setForm({ ...form, optionGroups: groups });
  }

  async function handleSave(e: FormEvent) {
    e.preventDefault();
    if (!form) return;
    setFormError('');
    if (!form.name.trim()) {
      setFormError('Dish name is required.');
      return;
    }
    if (form.name.trim().length > 100) {
      setFormError('Dish name must be at most 100 characters.');
      return;
    }
    if (!form.description.trim()) {
      setFormError('Description is required.');
      return;
    }
    if (!/^\d+(\.\d{1,2})?$/.test(form.price.trim())) {
      setFormError('Price must be a valid amount with up to 2 decimal places.');
      return;
    }
    for (const group of form.optionGroups) {
      if (!group.name.trim()) {
        setFormError('Every option group must have a name.');
        return;
      }
      if (group.options.length === 0) {
        setFormError(`Option group "${group.name}" needs at least one option.`);
        return;
      }
      for (const option of group.options) {
        if (!option.name.trim()) {
          setFormError(`Every option in "${group.name}" must have a name.`);
          return;
        }
        if (!/^-?\d+(\.\d{1,2})?$/.test(option.priceDelta.trim() || '0')) {
          setFormError(`Invalid price adjustment for option "${option.name}".`);
          return;
        }
      }
    }
    const body = {
      name: form.name.trim(),
      description: form.description.trim(),
      price: form.price.trim(),
      category: form.category,
      protein: form.protein.trim(),
      spiceLevel: form.spiceLevel,
      imageUrl: form.imageUrl.trim(),
      onShelf: form.onShelf,
      allergens: form.allergens,
      optionGroups: form.optionGroups.map((g) => ({
        name: g.name.trim(),
        required: g.required,
        options: g.options.map((o) => ({
          name: o.name.trim(),
          priceDelta: o.priceDelta.trim() || '0.00',
        })),
      })),
    };
    setSaving(true);
    try {
      if (form.id === null) {
        await api.post<AdminDish>('/api/admin/dishes', body);
        showToast('Dish created');
      } else {
        await api.put<AdminDish>(`/api/admin/dishes/${form.id}`, body);
        showToast('Dish updated');
      }
      setForm(null);
      await load();
    } catch (err) {
      setFormError(err instanceof Error ? err.message : 'Failed to save dish.');
    } finally {
      setSaving(false);
    }
  }

  return (
    <div>
      <div className="section-head">
        <div>
          <h1>Dish Management</h1>
          <p className="muted" style={{ margin: 0 }}>
            Create, edit, and manage on-shelf status of menu dishes.
          </p>
        </div>
        <button className="btn" onClick={() => { setFormError(''); setForm(emptyForm()); }}>
          New Dish
        </button>
      </div>

      {error && <div className="banner banner-danger">{error}</div>}

      <div className="toolbar">
        <input
          className="input"
          placeholder="Search dishes (max 50 chars)"
          maxLength={50}
          value={keyword}
          onChange={(e) => setKeyword(e.target.value.slice(0, 50))}
        />
        <select className="select" value={category} onChange={(e) => setCategory(e.target.value)}>
          <option value="">All categories</option>
          {CATEGORIES.map((c) => (
            <option key={c} value={c}>
              {c}
            </option>
          ))}
        </select>
      </div>

      <div className="card table-wrap">
        {loading ? (
          'Loading dishes...'
        ) : dishes.length === 0 ? (
          'No dishes found.'
        ) : (
          <table>
            <thead>
              <tr>
                <th>Image</th>
                <th>Name</th>
                <th>Category</th>
                <th>Price</th>
                <th>Spice</th>
                <th>Allergens</th>
                <th>Status</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {dishes.map((dish) => (
                <tr key={dish.id}>
                  <td>
                    {dish.imageUrl ? (
                      <img
                        src={dish.imageUrl}
                        alt={dish.name}
                        style={{
                          width: 54,
                          height: 42,
                          objectFit: 'cover',
                          borderRadius: 6,
                          background: '#e8ebef',
                        }}
                      />
                    ) : (
                      '-'
                    )}
                  </td>
                  <td>
                    <div style={{ fontWeight: 600 }}>{dish.name}</div>
                    <div className="small muted" style={{ maxWidth: 280 }}>
                      {dish.description}
                    </div>
                  </td>
                  <td>{dish.category}</td>
                  <td>{formatPrice(dish.price)}</td>
                  <td>{dish.spiceLevel}</td>
                  <td className="small">{dish.allergens.join(', ') || '-'}</td>
                  <td>
                    <span className={`badge ${dish.onShelf ? 'badge-green' : 'badge-grey'}`}>
                      {dish.onShelf ? 'On shelf' : 'Off shelf'}
                    </span>
                  </td>
                  <td>
                    <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
                      <button
                        className="btn btn-secondary btn-small"
                        onClick={() => {
                          setFormError('');
                          setForm(fromDish(dish));
                        }}
                      >
                        Edit
                      </button>
                      <button
                        className="btn btn-secondary btn-small"
                        onClick={() => toggleShelf(dish)}
                      >
                        {dish.onShelf ? 'Take off shelf' : 'Put on shelf'}
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>

      {form && (
        <div className="modal-backdrop" onClick={() => !saving && setForm(null)}>
          <div className="modal" onClick={(e) => e.stopPropagation()}>
            <div className="modal-header">
              <h2 style={{ margin: 0 }}>{form.id === null ? 'New Dish' : 'Edit Dish'}</h2>
              <button className="close-btn" onClick={() => setForm(null)} aria-label="Close">
                &times;
              </button>
            </div>
            <form onSubmit={handleSave}>
              <div className="modal-body">
                {formError && <div className="banner banner-danger">{formError}</div>}
                <div className="field">
                  <label htmlFor="dishName">Name</label>
                  <input
                    id="dishName"
                    className="input"
                    maxLength={100}
                    value={form.name}
                    onChange={(e) => setForm({ ...form, name: e.target.value })}
                  />
                </div>
                <div className="field">
                  <label htmlFor="dishDesc">Description</label>
                  <textarea
                    id="dishDesc"
                    className="textarea"
                    maxLength={500}
                    value={form.description}
                    onChange={(e) => setForm({ ...form, description: e.target.value })}
                  />
                </div>
                <div className="form-row">
                  <div className="field">
                    <label htmlFor="dishPrice">Price (¥)</label>
                    <input
                      id="dishPrice"
                      className="input"
                      placeholder="22.50"
                      value={form.price}
                      onChange={(e) => setForm({ ...form, price: e.target.value })}
                    />
                  </div>
                  <div className="field">
                    <label htmlFor="dishCategory">Category</label>
                    <select
                      id="dishCategory"
                      className="select"
                      value={form.category}
                      onChange={(e) => setForm({ ...form, category: e.target.value })}
                    >
                      {CATEGORIES.map((c) => (
                        <option key={c} value={c}>
                          {c}
                        </option>
                      ))}
                    </select>
                  </div>
                </div>
                <div className="form-row">
                  <div className="field">
                    <label htmlFor="dishProtein">Protein source</label>
                    <input
                      id="dishProtein"
                      className="input"
                      placeholder="e.g. Chicken, Tofu"
                      maxLength={100}
                      value={form.protein}
                      onChange={(e) => setForm({ ...form, protein: e.target.value })}
                    />
                  </div>
                  <div className="field">
                    <label htmlFor="dishSpice">Spice level</label>
                    <select
                      id="dishSpice"
                      className="select"
                      value={form.spiceLevel}
                      onChange={(e) => setForm({ ...form, spiceLevel: e.target.value })}
                    >
                      {SPICE_LEVELS.map((s) => (
                        <option key={s} value={s}>
                          {s}
                        </option>
                      ))}
                    </select>
                  </div>
                </div>

                <div className="field">
                  <label>Image</label>
                  <input
                    className="input"
                    type="file"
                    accept="image/jpeg,image/png,image/webp"
                    onChange={(e) => void handleUpload(e.target.files?.[0] || null)}
                    disabled={uploading}
                  />
                  {uploading && <span className="small muted">Uploading image...</span>}
                  <input
                    className="input"
                    placeholder="/images/seed/... or /uploads/..."
                    maxLength={300}
                    value={form.imageUrl}
                    onChange={(e) => setForm({ ...form, imageUrl: e.target.value })}
                  />
                  {form.imageUrl && (
                    <img
                      src={form.imageUrl}
                      alt="Dish preview"
                      style={{
                        width: 120,
                        height: 90,
                        objectFit: 'cover',
                        borderRadius: 8,
                        marginTop: 6,
                        background: '#e8ebef',
                      }}
                    />
                  )}
                </div>

                <div className="field">
                  <label>Allergens</label>
                  <div className="filter-chips">
                    {ALLERGENS.map((a) => {
                      const active = form.allergens.includes(a);
                      return (
                        <button
                          key={a}
                          type="button"
                          className={`chip ${active ? 'active' : ''}`}
                          onClick={() =>
                            setForm({
                              ...form,
                              allergens: active
                                ? form.allergens.filter((x) => x !== a)
                                : [...form.allergens, a],
                            })
                          }
                        >
                          {a}
                        </button>
                      );
                    })}
                  </div>
                </div>

                <label className="option-row" style={{ fontWeight: 600 }}>
                  <input
                    type="checkbox"
                    checked={form.onShelf}
                    onChange={(e) => setForm({ ...form, onShelf: e.target.checked })}
                  />
                  On shelf (visible to employees)
                </label>

                <div style={{ marginTop: 16 }}>
                  <div className="row-between" style={{ marginBottom: 8 }}>
                    <h3 style={{ margin: 0 }}>Option Groups</h3>
                    <button
                      type="button"
                      className="btn btn-secondary btn-small"
                      onClick={() =>
                        setForm({
                          ...form,
                          optionGroups: [
                            ...form.optionGroups,
                            { name: '', required: false, options: [{ name: '', priceDelta: '0.00' }] },
                          ],
                        })
                      }
                    >
                      Add Group
                    </button>
                  </div>
                  {form.optionGroups.length === 0 && (
                    <div className="small muted">No option groups configured.</div>
                  )}
                  {form.optionGroups.map((group, gi) => (
                    <div className="option-group" key={gi}>
                      <div className="row-between" style={{ marginBottom: 8 }}>
                        <input
                          className="input"
                          style={{ flex: 1 }}
                          placeholder="Group name (e.g. Bun)"
                          maxLength={100}
                          value={group.name}
                          onChange={(e) => updateGroup(gi, { name: e.target.value })}
                        />
                        <label className="option-row" style={{ margin: 0 }}>
                          <input
                            type="checkbox"
                            checked={group.required}
                            onChange={(e) => updateGroup(gi, { required: e.target.checked })}
                          />
                          Required
                        </label>
                        <button
                          type="button"
                          className="btn btn-secondary btn-small"
                          onClick={() =>
                            setForm({
                              ...form,
                              optionGroups: form.optionGroups.filter((_, i) => i !== gi),
                            })
                          }
                        >
                          Remove Group
                        </button>
                      </div>
                      {group.options.map((option, oi) => (
                        <div key={oi} style={{ display: 'flex', gap: 8, marginBottom: 6 }}>
                          <input
                            className="input"
                            placeholder="Option name"
                            maxLength={100}
                            value={option.name}
                            onChange={(e) => updateOption(gi, oi, { name: e.target.value })}
                          />
                          <input
                            className="input"
                            style={{ maxWidth: 110 }}
                            placeholder="+0.00"
                            value={option.priceDelta}
                            onChange={(e) => updateOption(gi, oi, { priceDelta: e.target.value })}
                          />
                          <button
                            type="button"
                            className="btn btn-secondary btn-small"
                            onClick={() =>
                              updateGroup(gi, {
                                options: group.options.filter((_, j) => j !== oi),
                              })
                            }
                            disabled={group.options.length <= 1}
                          >
                            Remove
                          </button>
                        </div>
                      ))}
                      <button
                        type="button"
                        className="btn btn-secondary btn-small"
                        onClick={() =>
                          updateGroup(gi, {
                            options: [...group.options, { name: '', priceDelta: '0.00' }],
                          })
                        }
                      >
                        Add Option
                      </button>
                    </div>
                  ))}
                </div>
              </div>
              <div className="modal-footer">
                <button
                  type="button"
                  className="btn btn-secondary"
                  onClick={() => setForm(null)}
                  disabled={saving}
                >
                  Cancel
                </button>
                <button type="submit" className="btn" disabled={saving || uploading}>
                  {saving ? 'Saving...' : 'Save Dish'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
      {toast && <div className="toast">{toast}</div>}
    </div>
  );
}
