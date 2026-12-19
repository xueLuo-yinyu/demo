export type Role = 'EMPLOYEE' | 'ADMIN';

export interface User {
  id: number;
  email: string;
  role: Role;
}

export interface LoginResponse {
  token: string;
  user: User;
}

export interface OptionItem {
  id: number;
  name: string;
  priceDelta: string;
}

export interface OptionGroup {
  id: number;
  name: string;
  required: boolean;
  options: OptionItem[];
}

export interface MenuItem {
  id: number;
  name: string;
  description: string;
  price: string;
  category: string;
  protein: string;
  spiceLevel: string;
  allergens: string[];
  imageUrl: string;
  remainingStock: number;
  soldOut: boolean;
  lowStock: boolean;
  optionGroups: OptionGroup[];
  recommendationScore?: number;
  recommendationReason?: string;
}

export interface MenuResponse {
  date: string;
  items: MenuItem[];
}

export interface DishDetail {
  id: number;
  name: string;
  description: string;
  price: string;
  category: string;
  protein: string;
  spiceLevel: string;
  allergens: string[];
  imageUrl: string;
  onShelf: boolean;
  remainingStock?: number;
  soldOut: boolean;
  optionGroups: OptionGroup[];
}

export interface Preference {
  allergens: string[];
  preferredCuisines: string[];
  spicePreference: string | null;
  flavorPreference: string | null;
  budgetMin: string | null;
  budgetMax: string | null;
  recommendEnabled: boolean;
}

export interface PreferenceRequest {
  allergens: string[];
  preferredCuisines: string[];
  spicePreference: string | null;
  flavorPreference: string | null;
  budgetMin: number | null;
  budgetMax: number | null;
  recommendEnabled: boolean;
}

export interface SelectedOption {
  id: number;
  name: string;
  priceDelta: string;
}

export interface OrderItem {
  id: number;
  dishId: number;
  dishName: string;
  imageUrl: string | null;
  unitPrice: string;
  optionsPrice: string;
  quantity: number;
  subtotal: string;
  options: SelectedOption[];
}

export interface Order {
  id: number;
  orderNo: string;
  deliveryDate: string;
  mealPeriod: string;
  address: string;
  status: string;
  totalAmount: string;
  createdAt: string;
  items: OrderItem[];
}

export interface ExistingOrder {
  id: number;
  orderNo: string;
  status: string;
}

export interface CheckoutInfo {
  effectiveDate: string;
  effectiveMeal: string;
  autoSwitched: boolean;
  existingOrder?: ExistingOrder;
  addresses: string[];
  budgetMin?: string;
  budgetMax?: string;
  serverTime: string;
}

export interface AdminDish {
  id: number;
  name: string;
  description: string;
  price: string;
  category: string;
  protein: string;
  spiceLevel: string;
  imageUrl: string;
  onShelf: boolean;
  allergens: string[];
  optionGroups: OptionGroup[];
}

export interface AdminDailyMenuItem {
  dishId: number;
  name: string;
  price: string;
  onShelf: boolean;
  totalStock: number;
  remainingStock: number;
}

export interface AdminDailyMenu {
  date: string;
  items: AdminDailyMenuItem[];
}

export interface StockSnapshotItem {
  dishId: number;
  remainingStock: number;
  lowStock: boolean;
  soldOut: boolean;
}

export interface StockSnapshot {
  date: string;
  items: StockSnapshotItem[];
}

export interface StockShortage {
  dishId: number;
  dishName: string;
  requestedQuantity: number;
  remainingStock: number;
}

export interface InsufficientStockData {
  items: StockShortage[];
}

export interface AiRecommendation {
  dishId: number;
  name: string;
  description: string;
  price: string;
  category: string;
  protein: string;
  spiceLevel: string;
  allergens: string[];
  imageUrl: string;
  remainingStock: number;
  lowStock: boolean;
  soldOut: boolean;
  optionGroups: OptionGroup[];
  reason: string;
}

export interface TodayOverview {
  totalOrders: number;
  totalRevenue: string;
  completedOrders: number;
  pendingOrders: number;
  cancelledOrders: number;
}

export interface MealDistribution {
  lunch: number;
  dinner: number;
}

export interface TrendPoint {
  date: string;
  orderCount: number;
  revenue: string;
}

export interface LowStockDish {
  dishId: number;
  name: string;
  remainingStock: number;
  totalStock: number;
  soldOut: boolean;
}

export interface Dashboard {
  today: string;
  todayOverview: TodayOverview;
  topDishes: { name: string; quantity: number; revenue: string }[];
  mealDistribution: MealDistribution;
  trend: TrendPoint[];
  lowStockDishes: LowStockDish[];
}
