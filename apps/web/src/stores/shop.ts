import { defineStore } from "pinia";
import { computed, ref, watch } from "vue";
import type {
  AdminCouponInput,
  AdminCouponTemplate,
  AdminStats,
  CartLine,
  Category,
  Coupon,
  CouponTemplate,
  Ledger,
  Order,
  Product,
  StoreInfo,
} from "../data/catalog";
import { api, useAuth } from "./auth";

const emptyAdminStats = (): AdminStats => ({
  revenue: 0,
  orderCount: 0,
  activeCount: 0,
  todayRevenue: 0,
  todayOrderCount: 0,
  completedCount: 0,
  cancelledCount: 0,
  discountTotal: 0,
  statusCounts: {},
});

export const useShop = defineStore("shop", () => {
  const auth = useAuth();
  const products = ref<Product[]>([]);
  const categories = ref<Category[]>([]);
  const templates = ref<CouponTemplate[]>([]);
  const cart = ref<CartLine[]>([]);
  const points = ref(0);
  const ledger = ref<Ledger[]>([]);
  const coupons = ref<Coupon[]>([]);
  const orders = ref<Order[]>([]);
  const adminOrders = ref<Order[]>([]);
  const adminStats = ref<AdminStats>(emptyAdminStats());
  const adminCoupons = ref<AdminCouponTemplate[]>([]);
  const notice = ref("");
  const storageWarning = ref("");
  const stores = ref<StoreInfo[]>([]);
  const locating = ref(false);
  const located = ref(false);

  function storedStore(): StoreInfo | null {
    try {
      const value = JSON.parse(localStorage.getItem("chaxu-store") || "null");
      return value && typeof value.id === "number" && typeof value.name === "string"
        ? { ...value, distanceMeters: null }
        : null;
    } catch {
      return null;
    }
  }
  const selectedStore = ref<StoreInfo | null>(storedStore());

  function selectStore(store: StoreInfo) {
    selectedStore.value = store;
    try {
      localStorage.setItem("chaxu-store", JSON.stringify(store));
    } catch {
      /* 存储不可用时仅当前页面保留所选门店 */
    }
  }

  function browserCoordinates(): Promise<{ latitude: number; longitude: number } | null> {
    if (typeof navigator === "undefined" || !navigator.geolocation) return Promise.resolve(null);
    return new Promise((resolve) => {
      const timer = setTimeout(() => resolve(null), 9000);
      navigator.geolocation.getCurrentPosition(
        (position) => {
          clearTimeout(timer);
          resolve({ latitude: position.coords.latitude, longitude: position.coords.longitude });
        },
        () => {
          clearTimeout(timer);
          resolve(null);
        },
        { enableHighAccuracy: false, timeout: 8000, maximumAge: 300000 },
      );
    });
  }

  async function fetchStores(latitude?: number, longitude?: number) {
    const query = latitude == null || longitude == null ? "" : `?latitude=${latitude}&longitude=${longitude}`;
    stores.value = await api<StoreInfo[]>(`/api/stores${query}`);
  }

  async function loadStores() {
    if (locating.value) return;
    locating.value = true;
    located.value = false;
    try {
      // 先按预设顺序渲染，定位被拒绝或超时也不阻塞选店流程。
      await fetchStores();
      const position = await browserCoordinates();
      if (!position) return;
      located.value = true;
      await fetchStores(position.latitude, position.longitude);
    } catch (error) {
      stores.value = [];
      tell(error instanceof Error ? error.message : "门店列表加载失败，请稍后重试。");
    } finally {
      locating.value = false;
    }
  }

  let timer: ReturnType<typeof setTimeout>;
  function tell(message: string) {
    notice.value = message;
    clearTimeout(timer);
    timer = setTimeout(() => {
      notice.value = "";
    }, 4000);
  }

  const total = computed(() =>
    cart.value.reduce((sum, line) => sum + line.price * line.quantity, 0),
  );
  const count = computed(() =>
    cart.value.reduce((sum, line) => sum + line.quantity, 0),
  );
  const availableCoupons = computed(() =>
    coupons.value.filter((coupon) => coupon.status === "AVAILABLE" && coupon.expiresAt > Date.now()),
  );

  const cartStorageKey = () => (auth.user ? `chaxu-cart-${auth.user.id}` : "");
  function restoreCart(): CartLine[] {
    try {
      const value = JSON.parse(localStorage.getItem(cartStorageKey()) || "[]");
      if (Array.isArray(value))
        return value.filter(
          (line) =>
            line && typeof line.key === "string" && Number.isFinite(line.quantity) && line.quantity > 0,
        );
    } catch {
      /* 存储不可用时使用内存购物袋 */
    }
    return [];
  }
  watch(
    cart,
    (value) => {
      try {
        if (auth.user) localStorage.setItem(cartStorageKey(), JSON.stringify(value));
      } catch {
        storageWarning.value = "浏览器存储不可用，购物袋仅在当前页面保留。";
      }
    },
    { deep: true, flush: "sync" },
  );

  async function loadCatalog() {
    try {
      const [productList, categoryList] = await Promise.all([
        api<Product[]>("/api/products"),
        api<Category[]>("/api/categories"),
      ]);
      products.value = productList;
      categories.value = categoryList;
      storageWarning.value = "";
    } catch {
      products.value = [];
      categories.value = [];
      storageWarning.value = "商品目录暂时无法加载，请确认后端已启动并监听 8082 端口。";
      return;
    }
    try {
      templates.value = await api<CouponTemplate[]>("/api/coupon-templates");
    } catch {
      templates.value = [];
    }
  }
  void loadCatalog();

  async function refreshMember() {
    if (!auth.user) {
      points.value = 0;
      ledger.value = [];
      coupons.value = [];
      return;
    }
    try {
      const [pointsView, couponList] = await Promise.all([
        api<{ points: number; ledger: Ledger[] }>("/api/me/points"),
        api<Coupon[]>("/api/me/coupons"),
      ]);
      points.value = pointsView.points;
      ledger.value = pointsView.ledger;
      coupons.value = couponList;
    } catch (error) {
      tell(error instanceof Error ? error.message : "会员信息加载失败，请稍后重试。");
    }
  }

  async function refreshOrders() {
    if (!auth.user) {
      orders.value = [];
      return;
    }
    try {
      orders.value = await api<Order[]>("/api/orders");
    } catch (error) {
      tell(error instanceof Error ? error.message : "订单加载失败，请稍后重试。");
    }
  }

  async function loadAdmin() {
    if (!auth.isStaff) return;
    try {
      const [list, stats, couponList] = await Promise.all([
        api<Order[]>("/api/admin/orders"),
        api<AdminStats>("/api/admin/stats"),
        api<AdminCouponTemplate[]>("/api/admin/coupons"),
      ]);
      adminOrders.value = list;
      adminStats.value = stats;
      adminCoupons.value = couponList;
    } catch (error) {
      tell(error instanceof Error ? error.message : "门店数据加载失败，请稍后重试。");
    }
  }

  watch(
    () => auth.user?.id,
    (id) => {
      cart.value = id ? restoreCart() : [];
      if (!id) {
        points.value = 0;
        ledger.value = [];
        coupons.value = [];
        orders.value = [];
        adminOrders.value = [];
        adminStats.value = emptyAdminStats();
        adminCoupons.value = [];
        return;
      }
      void refreshMember();
      void refreshOrders();
      if (auth.isStaff) void loadAdmin();
    },
    { flush: "sync", immediate: true },
  );

  async function allowed() {
    try {
      return await auth.shoppingAccess();
    } catch (error) {
      tell(error instanceof Error ? error.message : "暂时无法验证登录状态，请重试。");
      return false;
    }
  }

  async function add(line: Omit<CartLine, "quantity">) {
    if (!await allowed()) return false;
    const product = products.value.find((item) => item.id === line.productId);
    if (!product?.available) return tell("这款饮品暂时售罄，请选择其他饮品。");
    const found = cart.value.find((item) => item.key === line.key);
    if (found) found.quantity += 1;
    else cart.value.push({ ...line, quantity: 1 });
    tell(`已加入 ${line.name}`);
    return true;
  }

  function quantity(key: string, delta: number) {
    const line = cart.value.find((item) => item.key === key);
    if (!line) return;
    line.quantity += delta;
    cart.value = cart.value.filter((item) => item.quantity > 0);
  }

  function clear() {
    cart.value = [];
  }

  async function redeem(templateId: number) {
    if (!await allowed()) return false;
    const template = templates.value.find((item) => item.id === templateId);
    if (!template) return tell("优惠券模板不存在。");
    try {
      const result = await api<{ coupon: Coupon; points: number }>("/api/coupon-redemptions", {
        requestId: crypto.randomUUID(),
        templateId,
      });
      points.value = result.points;
      await Promise.all([refreshMember(), loadCatalog()]);
      tell(`兑换成功，「${result.coupon.name}」已放入券包。`);
      return true;
    } catch (error) {
      tell(error instanceof Error ? error.message : "兑换失败，请稍后重试。");
      return false;
    }
  }

  async function checkout(couponId: number | null) {
    if (!await allowed()) return false;
    if (!cart.value.length) return false;
    if (cart.value.some((line) => !products.value.find((item) => item.id === line.productId)?.available)) {
      tell("购物袋中有售罄饮品，请先移除。");
      return false;
    }
    try {
      const created = await api<Order>("/api/orders", {
        requestId: crypto.randomUUID(),
        couponId: couponId ?? null,
        items: cart.value.map((line) => ({
          productId: line.productId,
          variantId: line.variantId,
          optionIds: line.optionIds,
          quantity: line.quantity,
        })),
      });
      const paid = await api<Order>(`/api/orders/${created.id}/mock-payment`, {});
      if (paid.status === "CANCELLED") {
        await refreshOrders();
        tell("订单支付超时已关闭，请重新下单。");
        return false;
      }
      cart.value = [];
      await Promise.all([refreshOrders(), refreshMember()]);
      tell(`模拟支付成功，获得 ${paid.earned} 积分。`);
      return true;
    } catch (error) {
      tell(error instanceof Error ? error.message : "下单失败，请稍后重试。");
      return false;
    }
  }

  async function staffAllowed() {
    if (!auth.isStaff) {
      tell("仅授权店员可以管理门店。");
      return false;
    }
    if (auth.isLoggingOut) return false;
    const expected = auth.user?.id;
    try {
      await api("/api/admin/access", {});
      return !auth.isLoggingOut && auth.isStaff && auth.user?.id === expected;
    } catch (error) {
      tell(error instanceof Error ? error.message : "无法验证店员权限。");
      return false;
    }
  }

  async function advance(id: number) {
    if (!auth.isStaff) return tell("仅授权店员可以处理订单。");
    if (!await staffAllowed()) return;
    try {
      await api(`/api/admin/orders/${id}/advance`, {});
      await Promise.all([loadAdmin(), refreshOrders()]);
      tell("订单状态已更新。");
    } catch (error) {
      tell(error instanceof Error ? error.message : "订单处理失败，请稍后重试。");
    }
  }

  async function toggleProduct(id: number) {
    if (!auth.isStaff) return tell("仅授权店员可以管理商品。");
    if (!await staffAllowed()) return;
    const product = products.value.find((item) => item.id === id);
    if (!product) return;
    try {
      await api(`/api/admin/products/${id}/availability`, { available: !product.available });
      await Promise.all([loadCatalog(), loadAdmin()]);
      tell(product.available ? "已标记售罄。" : "已恢复在售。");
    } catch (error) {
      tell(error instanceof Error ? error.message : "商品状态更新失败，请稍后重试。");
    }
  }

  async function setAllProducts(available: boolean) {
    if (!auth.isStaff) return tell("仅授权店员可以管理商品。");
    if (!await staffAllowed()) return;
    try {
      await api<number>("/api/admin/products/availability", { available });
      await Promise.all([loadCatalog(), loadAdmin()]);
      tell(available ? "全部饮品已恢复在售。" : "全部饮品已标记售罄。");
    } catch (error) {
      tell(error instanceof Error ? error.message : "商品状态更新失败，请稍后重试。");
    }
  }

  async function saveCoupon(id: number | null, body: AdminCouponInput) {
    if (!auth.isStaff) {
      tell("仅授权店员可以管理优惠券。");
      return false;
    }
    if (!await staffAllowed()) return false;
    try {
      await api<AdminCouponTemplate>(
        id == null ? "/api/admin/coupons" : `/api/admin/coupons/${id}`,
        body,
      );
      await loadAdmin();
      tell(id == null ? "优惠券模板已创建。" : "优惠券模板已更新。");
      return true;
    } catch (error) {
      tell(error instanceof Error ? error.message : "优惠券保存失败，请稍后重试。");
      return false;
    }
  }

  async function setCouponEnabled(id: number, enabled: boolean) {
    if (!auth.isStaff) return tell("仅授权店员可以管理优惠券。");
    if (!await staffAllowed()) return;
    try {
      await api<AdminCouponTemplate>(`/api/admin/coupons/${id}/enabled`, { enabled });
      await loadAdmin();
      tell(enabled ? "优惠券已启用。" : "优惠券已停用。");
    } catch (error) {
      tell(error instanceof Error ? error.message : "优惠券状态更新失败，请稍后重试。");
    }
  }

  return {
    products,
    categories,
    templates,
    cart,
    points,
    ledger,
    coupons,
    orders,
    adminOrders,
    adminStats,
    adminCoupons,
    notice,
    storageWarning,
    stores,
    locating,
    located,
    selectedStore,
    total,
    count,
    availableCoupons,
    tell,
    add,
    quantity,
    clear,
    selectStore,
    loadStores,
    redeem,
    checkout,
    advance,
    toggleProduct,
    setAllProducts,
    saveCoupon,
    setCouponEnabled,
    loadAdmin,
    refreshOrders,
    refreshMember,
  };
});
