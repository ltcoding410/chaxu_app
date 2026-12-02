export interface Variant {
  id: number;
  name: string;
  price: number;
}

export interface ProductOption {
  id: number;
  group: string;
  name: string;
  price: number;
}

export interface Product {
  id: number;
  name: string;
  english: string;
  description: string;
  price: number;
  category: string;
  tone: string;
  tea: string;
  badge?: string | null;
  available: boolean;
  variants: Variant[];
  options: ProductOption[];
}

export interface Category {
  id: number;
  name: string;
}

export type StoreStatus = "OPEN" | "CLOSED" | "PAUSED";

export interface StoreInfo {
  id: number;
  name: string;
  address: string;
  latitude: number;
  longitude: number;
  openTime: string;
  closeTime: string;
  status: StoreStatus;
  distanceMeters: number | null;
}

export interface CouponTemplate {
  id: number;
  name: string;
  pointsCost: number;
  discount: number;
  minimum: number;
  validDays: number;
  perUserLimit: number;
  remainingStock: number;
}

export type CouponStatus = "AVAILABLE" | "LOCKED" | "USED" | "EXPIRED";

export interface Coupon {
  id: number;
  templateId: number;
  name: string;
  discount: number;
  minimum: number;
  status: CouponStatus;
  expiresAt: number;
}

export interface CartLine {
  key: string;
  productId: number;
  variantId: number;
  optionIds: number[];
  name: string;
  spec: string;
  price: number;
  quantity: number;
}

export type OrderStatus =
  | "PENDING_PAYMENT"
  | "PAID"
  | "PREPARING"
  | "READY"
  | "COMPLETED"
  | "CANCELLED";

export interface OrderItem {
  productId: number;
  variantId: number;
  optionIds: number[];
  name: string;
  spec: string;
  price: number;
  quantity: number;
}

export interface Order {
  id: number;
  orderNo: string;
  pickupCode: string;
  status: OrderStatus;
  total: number;
  discount: number;
  paid: number;
  earned: number;
  createdAt: number;
  items: OrderItem[];
  customer?: string | null;
}

export interface Ledger {
  id: number;
  label: string;
  amount: number;
  time: number;
}

export interface AdminStats {
  revenue: number;
  orderCount: number;
  activeCount: number;
  todayRevenue: number;
  todayOrderCount: number;
  completedCount: number;
  cancelledCount: number;
  discountTotal: number;
  statusCounts: Record<string, number>;
}

export interface AdminCouponTemplate extends CouponTemplate {
  enabled: boolean;
  startsAt: number | null;
  endsAt: number | null;
  issuedCount: number;
  usedCount: number;
  availableCount: number;
}

export interface AdminCouponInput {
  name: string;
  pointsCost: number;
  discount: number;
  minimum: number;
  validDays: number;
  perUserLimit: number;
  remainingStock: number;
  enabled: boolean;
}

export const money = (cents: number) =>
  new Intl.NumberFormat("zh-CN", {
    style: "currency",
    currency: "CNY",
    maximumFractionDigits: 2,
  }).format(cents / 100);

export const minimumText = (cents: number) =>
  `满 ${cents % 100 === 0 ? cents / 100 : (cents / 100).toFixed(2)} 元可用`;

export const storeStatusText = (status: StoreStatus) =>
  ({ OPEN: "营业中", CLOSED: "休息中", PAUSED: "暂停营业" })[status] ?? "营业中";

export const distanceText = (meters: number | null) =>
  meters == null
    ? "距离未知"
    : meters < 1000
      ? `约 ${meters} 米`
      : `约 ${(meters / 1000).toFixed(1)} 公里`;

export const orderStatusText = (status: OrderStatus) =>
  ({
    PENDING_PAYMENT: "待支付",
    PAID: "待接单",
    PREPARING: "制作中",
    READY: "待取餐",
    COMPLETED: "已完成",
    CANCELLED: "已取消",
  })[status];
