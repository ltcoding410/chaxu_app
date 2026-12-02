<script setup lang="ts">
import { computed, onMounted, reactive, ref } from "vue";
import { useRoute } from "vue-router";
import {
  ShoppingBag,
  Coins,
  Coffee,
  ArrowRight,
  Check,
  CircleHelp,
  Ticket,
  Search,
  RefreshCw,
  Plus,
  Pencil,
  X,
  Save,
  BadgePercent,
} from "lucide-vue-next";
import { useShop } from "../stores/shop";
import { useAuth } from "../stores/auth";
import {
  money,
  orderStatusText,
  type AdminCouponInput,
  type AdminCouponTemplate,
  type Order,
} from "../data/catalog";
const auth = useAuth();
const shop = useShop(),
  route = useRoute();
const tab = computed(() =>
  route.query.tab === "products"
    ? "products"
    : route.query.tab === "coupons"
      ? "coupons"
      : "orders",
);
const orders = computed(() => shop.adminOrders);
const products = computed(() => shop.products);
const coupons = computed(() => shop.adminCoupons);
const stats = computed(() => shop.adminStats);
const revenue = computed(() => stats.value.revenue);
const active = computed(() => stats.value.activeCount);
const inSale = computed(
  () => shop.products.filter((product) => product.available).length,
);
const activeCoupons = computed(
  () => coupons.value.filter((coupon) => coupon.enabled).length,
);
const totalOrderCount = computed(() => {
  const counts = Object.values(stats.value.statusCounts ?? {});
  return counts.length
    ? counts.reduce((sum, count) => sum + count, 0)
    : orders.value.length;
});
const nextLabel: Record<string, string> = {
  PENDING_PAYMENT: "待顾客支付",
  PAID: "接单并制作",
  PREPARING: "制作完成",
  READY: "确认已取餐",
  COMPLETED: "已完成",
  CANCELLED: "已取消",
};
const canAdvance = (order: Order) =>
  ["PAID", "PREPARING", "READY"].includes(order.status);
const statusFilters = [
  { value: "ALL", label: "全部" },
  { value: "PAID", label: "待接单" },
  { value: "PREPARING", label: "制作中" },
  { value: "READY", label: "待取餐" },
  { value: "COMPLETED", label: "已完成" },
  { value: "PENDING_PAYMENT", label: "待支付" },
  { value: "CANCELLED", label: "已取消" },
];
const orderStatus = ref("ALL");
const orderQuery = ref("");
const statusCount = (status: string) => stats.value.statusCounts?.[status] ?? 0;
const filteredOrders = computed(() => {
  const keyword = orderQuery.value.trim().toLowerCase();
  return orders.value.filter((order) => {
    if (orderStatus.value !== "ALL" && order.status !== orderStatus.value)
      return false;
    if (!keyword) return true;
    const text = `${order.pickupCode} ${order.orderNo} ${order.customer ?? ""} ${order.items
      .map((item) => item.name)
      .join(" ")}`.toLowerCase();
    return text.includes(keyword);
  });
});
const datetime = (time: number) =>
  new Intl.DateTimeFormat("zh-CN", {
    month: "2-digit",
    day: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
  }).format(time);

const productQuery = ref("");
const filteredProducts = computed(() => {
  const keyword = productQuery.value.trim().toLowerCase();
  if (!keyword) return products.value;
  return products.value.filter((product) =>
    `${product.name} ${product.english} ${product.category}`
      .toLowerCase()
      .includes(keyword),
  );
});

const couponDialog = ref<HTMLDialogElement>();
const editingCouponId = ref<number | null>(null);
const couponError = ref("");
const couponBusy = ref(false);
const couponForm = reactive({
  name: "",
  pointsCost: 100,
  discount: 5,
  minimum: 20,
  validDays: 30,
  perUserLimit: 3,
  remainingStock: 100,
  enabled: true,
});
function resetCouponForm() {
  Object.assign(couponForm, {
    name: "",
    pointsCost: 100,
    discount: 5,
    minimum: 20,
    validDays: 30,
    perUserLimit: 3,
    remainingStock: 100,
    enabled: true,
  });
}
function openCreateCoupon() {
  editingCouponId.value = null;
  couponError.value = "";
  resetCouponForm();
  couponDialog.value?.showModal();
}
function openEditCoupon(coupon: AdminCouponTemplate) {
  editingCouponId.value = coupon.id;
  couponError.value = "";
  Object.assign(couponForm, {
    name: coupon.name,
    pointsCost: coupon.pointsCost,
    discount: coupon.discount / 100,
    minimum: coupon.minimum / 100,
    validDays: coupon.validDays,
    perUserLimit: coupon.perUserLimit,
    remainingStock: coupon.remainingStock,
    enabled: coupon.enabled,
  });
  couponDialog.value?.showModal();
}
function closeCouponDialog() {
  couponDialog.value?.close();
}
function couponState(coupon: AdminCouponTemplate) {
  if (!coupon.enabled) return "已停用";
  if (coupon.remainingStock <= 0) return "已兑完";
  return "可兑换";
}
async function submitCoupon() {
  couponError.value = "";
  const discount = Math.round(Number(couponForm.discount) * 100);
  const minimum = Math.round(Number(couponForm.minimum) * 100);
  const pointsCost = Math.round(Number(couponForm.pointsCost));
  const validDays = Math.round(Number(couponForm.validDays));
  const perUserLimit = Math.round(Number(couponForm.perUserLimit));
  const remainingStock = Math.round(Number(couponForm.remainingStock));
  if (!couponForm.name.trim()) {
    couponError.value = "请填写券名称。";
    return;
  }
  if (!Number.isFinite(discount) || discount <= 0) {
    couponError.value = "券面额需要大于 0 元。";
    return;
  }
  if (!Number.isFinite(minimum) || minimum < 0) {
    couponError.value = "使用门槛不能为负数。";
    return;
  }
  if (minimum < discount) {
    couponError.value = "使用门槛不能低于券面额。";
    return;
  }
  if (!Number.isFinite(pointsCost) || pointsCost < 1) {
    couponError.value = "所需积分至少为 1。";
    return;
  }
  if (!Number.isFinite(validDays) || validDays < 1) {
    couponError.value = "有效期至少为 1 天。";
    return;
  }
  if (!Number.isFinite(perUserLimit) || perUserLimit < 1) {
    couponError.value = "每人限兑数量至少为 1。";
    return;
  }
  if (!Number.isFinite(remainingStock) || remainingStock < 0) {
    couponError.value = "剩余库存不能为负数。";
    return;
  }
  const body: AdminCouponInput = {
    name: couponForm.name.trim(),
    pointsCost,
    discount,
    minimum,
    validDays,
    perUserLimit,
    remainingStock,
    enabled: couponForm.enabled,
  };
  couponBusy.value = true;
  const saved = await shop.saveCoupon(editingCouponId.value, body);
  couponBusy.value = false;
  if (saved) closeCouponDialog();
}
onMounted(() => {
  if (auth.isStaff) void shop.loadAdmin();
});
</script>
<template>
  <div class="standard-page admin-page">
    <div class="page-heading admin-heading">
      <div>
        <p class="eyebrow">把每一杯，认真做好</p>
        <h1>门店工作台</h1>
        <p>城市花园店 · 今天也是茶香满满的一天。</p>
      </div>
      <span class="soft-tag"><span class="status-dot"></span>营业中</span>
    </div>
    <div class="admin-demo-note">
      <CircleHelp :size="17" aria-hidden="true" /><span
        >{{
          auth.isStaff
            ? "已验证店员身份。订单、积分、商品状态与优惠券模板均保存到服务器，模拟支付不会产生真实扣款。"
            : "当前为只读浏览，处理订单、管理商品与优惠券需要店员权限。"
        }}</span
      >
    </div>
    <div class="stats-grid four">
      <article>
        <span>今日实付</span><strong>{{ money(stats.todayRevenue) }}</strong
        ><Coins :size="22" aria-hidden="true" />
      </article>
      <article>
        <span>今日订单</span
        ><strong>{{ stats.todayOrderCount }}<small>单</small></strong
        ><ShoppingBag :size="22" aria-hidden="true" />
      </article>
      <article>
        <span>待处理订单</span><strong>{{ active }}<small>单</small></strong
        ><Coffee :size="22" aria-hidden="true" />
      </article>
      <article>
        <span>累计实付</span><strong>{{ money(revenue) }}</strong
        ><BadgePercent :size="22" aria-hidden="true" />
      </article>
    </div>
    <div class="admin-summary" aria-label="门店汇总">
      <span>累计订单<strong>{{ totalOrderCount }}</strong>单</span>
      <span>已完成<strong>{{ stats.completedCount }}</strong>单</span>
      <span>已取消<strong>{{ stats.cancelledCount }}</strong>单</span>
      <span>优惠让利<strong>{{ money(stats.discountTotal) }}</strong></span>
    </div>
    <nav class="category-tabs" aria-label="后台功能">
      <RouterLink to="/admin" :class="{ selected: tab === 'orders' }"
        >订单处理</RouterLink
      ><RouterLink
        to="/admin?tab=products"
        :class="{ selected: tab === 'products' }"
        >商品管理</RouterLink
      ><RouterLink
        to="/admin?tab=coupons"
        :class="{ selected: tab === 'coupons' }"
        >券管理</RouterLink
      >
    </nav>
    <section v-if="tab === 'orders'" class="white-section">
      <div class="section-heading">
        <div>
          <h2>订单看板</h2>
          <span class="muted">接单 → 制作 → 取餐</span>
        </div>
        <button
          class="button secondary"
          :disabled="!auth.isStaff"
          @click="shop.loadAdmin()"
        >
          <RefreshCw :size="15" aria-hidden="true" />刷新
        </button>
      </div>
      <div class="admin-toolbar">
        <nav class="category-tabs admin-status-tabs" aria-label="订单状态筛选">
          <button
            v-for="item in statusFilters"
            :key="item.value"
            type="button"
            :class="{ selected: orderStatus === item.value }"
            @click="orderStatus = item.value"
          >
            {{ item.label
            }}<span class="filter-count">{{
              item.value === "ALL"
                ? totalOrderCount
                : statusCount(item.value)
            }}</span>
          </button>
        </nav>
        <label class="search-box admin-search">
          <Search :size="15" aria-hidden="true" />
          <span class="sr-only">搜索订单</span>
          <input
            v-model="orderQuery"
            type="search"
            placeholder="取餐码、顾客或饮品"
          />
        </label>
      </div>
      <div class="empty-state" v-if="!orders.length">
        <Coffee :size="34" aria-hidden="true" />
        <h3>还没有需要处理的订单</h3>
        <p>顾客下单并完成模拟支付后，订单会出现在这里。</p>
        <RouterLink to="/" class="button secondary"
          >前往顾客端<ArrowRight :size="16" aria-hidden="true"
        /></RouterLink>
      </div>
      <div class="empty-state compact" v-else-if="!filteredOrders.length">
        <Coffee :size="28" aria-hidden="true" />
        <h3>没有符合筛选的订单</h3>
        <p>换一个状态或搜索关键词试试。</p>
      </div>
      <div class="table-scroll" v-else>
        <table>
          <caption class="sr-only">
            门店订单
          </caption>
          <thead>
            <tr>
              <th scope="col">取餐码 / 饮品</th>
              <th scope="col">顾客 / 下单时间</th>
              <th scope="col">金额</th>
              <th scope="col">订单状态</th>
              <th scope="col">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="o in filteredOrders" :key="o.id">
              <td>
                <strong>{{ o.pickupCode }}</strong>
                <p>{{ o.items.map((l) => `${l.name} ×${l.quantity}`).join("、") }}</p>
                <p class="muted">{{ o.orderNo }}</p>
              </td>
              <td>
                <p>{{ o.customer || "顾客" }}</p>
                <p>{{ datetime(o.createdAt) }}</p>
              </td>
              <td>
                <strong>{{ money(o.paid) }}</strong>
                <p v-if="o.discount">
                  原价 {{ money(o.total) }} · 优惠 {{ money(o.discount) }}
                </p>
              </td>
              <td>
                <span class="soft-tag">{{ orderStatusText(o.status) }}</span>
              </td>
              <td>
                <button
                  class="button secondary"
                  :disabled="!auth.isStaff || !canAdvance(o)"
                  @click="shop.advance(o.id)"
                >
                  {{ nextLabel[o.status]
                  }}<Check v-if="!canAdvance(o)" :size="15" aria-hidden="true" /><ArrowRight
                    v-else
                    :size="15"
                    aria-hidden="true"
                  />
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>
    <section v-else-if="tab === 'products'" class="white-section">
      <div class="section-heading">
        <div>
          <h2>饮品在售管理</h2>
          <span class="muted"
            >{{ inSale }} / {{ products.length }} 款在售</span
          >
        </div>
        <div class="admin-actions">
          <button
            class="button secondary"
            :disabled="!auth.isStaff"
            @click="shop.setAllProducts(true)"
          >
            全部上架
          </button>
          <button
            class="button secondary"
            :disabled="!auth.isStaff"
            @click="shop.setAllProducts(false)"
          >
            全部售罄
          </button>
        </div>
      </div>
      <div class="admin-toolbar">
        <p class="section-note admin-toolbar-note">
          全局上下架会立即同步到顾客端商品目录。
        </p>
        <label class="search-box admin-search">
          <Search :size="15" aria-hidden="true" />
          <span class="sr-only">搜索商品</span>
          <input
            v-model="productQuery"
            type="search"
            placeholder="饮品名称或分类"
          />
        </label>
      </div>
      <div class="empty-state compact" v-if="!filteredProducts.length">
        <Coffee :size="28" aria-hidden="true" />
        <h3>没有匹配的饮品</h3>
        <p>换一个名称或分类关键词试试。</p>
      </div>
      <div class="table-scroll" v-else>
        <table>
          <caption class="sr-only">
            商品上下架管理
          </caption>
          <thead>
            <tr>
              <th scope="col">饮品名称</th>
              <th scope="col">分类</th>
              <th scope="col">起售价</th>
              <th scope="col">售卖状态</th>
              <th scope="col">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="p in filteredProducts" :key="p.id">
              <td>
                <strong>{{ p.name }}</strong>
                <p>{{ p.english }}</p>
              </td>
              <td>{{ p.category }}</td>
              <td>{{ money(p.price) }}</td>
              <td>
                <span class="soft-tag">{{
                  p.available ? "在售" : "已售罄"
                }}</span>
              </td>
              <td>
                <button
                  class="button secondary"
                  :disabled="!auth.isStaff"
                  @click="shop.toggleProduct(p.id)"
                >
                  {{ p.available ? "标记售罄" : "恢复在售" }}
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>
    <section v-else class="white-section">
      <div class="section-heading">
        <div>
          <h2>优惠券管理</h2>
          <span class="muted"
            >{{ activeCoupons }} / {{ coupons.length }} 个模板开放中</span
          >
        </div>
        <button
          class="button primary"
          :disabled="!auth.isStaff"
          @click="openCreateCoupon"
        >
          <Plus :size="16" aria-hidden="true" />新建券模板
        </button>
      </div>
      <div class="admin-toolbar">
        <p class="section-note admin-toolbar-note">
          顾客使用积分兑换优惠券；停用或库存为 0 的模板不会出现在顾客端。
        </p>
      </div>
      <div class="empty-state compact" v-if="!coupons.length">
        <Ticket :size="30" aria-hidden="true" />
        <h3>还没有券模板</h3>
        <p>{{ auth.isStaff ? "新建一个模板，让顾客用积分兑换优惠券。" : "登录店员账号后可查看券模板。" }}</p>
      </div>
      <div class="table-scroll" v-else>
        <table>
          <caption class="sr-only">
            优惠券模板管理
          </caption>
          <thead>
            <tr>
              <th scope="col">券模板</th>
              <th scope="col">优惠规则</th>
              <th scope="col">所需积分</th>
              <th scope="col">库存 / 限兑</th>
              <th scope="col">发放情况</th>
              <th scope="col">状态</th>
              <th scope="col">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="c in coupons" :key="c.id">
              <td>
                <strong>{{ c.name }}</strong>
                <p>兑换后 {{ c.validDays }} 天内有效</p>
              </td>
              <td>
                <p>满 {{ money(c.minimum) }} 减 {{ money(c.discount) }}</p>
              </td>
              <td>{{ c.pointsCost }} <small>积分</small></td>
              <td>
                <p>剩余 {{ c.remainingStock }} 张</p>
                <p>每人限兑 {{ c.perUserLimit }} 张</p>
              </td>
              <td>
                <p>已发放 {{ c.issuedCount }} 张</p>
                <p>已使用 {{ c.usedCount }} 张 · 可用 {{ c.availableCount }} 张</p>
              </td>
              <td>
                <span class="soft-tag">{{ couponState(c) }}</span>
              </td>
              <td>
                <div class="table-actions">
                  <button
                    class="text-button"
                    type="button"
                    :disabled="!auth.isStaff"
                    @click="openEditCoupon(c)"
                  >
                    <Pencil :size="14" aria-hidden="true" />编辑
                  </button>
                  <button
                    class="text-button"
                    type="button"
                    :disabled="!auth.isStaff"
                    @click="shop.setCouponEnabled(c.id, !c.enabled)"
                  >
                    {{ c.enabled ? "停用" : "启用" }}
                  </button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>
    <dialog ref="couponDialog" class="coupon-dialog">
      <div class="dialog-top">
        <p class="eyebrow">
          {{ editingCouponId ? "编辑券模板" : "新建券模板" }}
        </p>
        <button
          class="icon-button"
          type="button"
          aria-label="关闭"
          @click="closeCouponDialog"
        >
          <X :size="17" aria-hidden="true" />
        </button>
      </div>
      <h2>{{ editingCouponId ? "调整优惠券规则" : "创建优惠券模板" }}</h2>
      <form class="admin-form" @submit.prevent="submitCoupon">
        <label>
          券名称
          <input
            v-model="couponForm.name"
            maxlength="120"
            required
            placeholder="例如：工作日午茶券"
          />
        </label>
        <div class="form-row">
          <label>
            面额（元）
            <input
              v-model.number="couponForm.discount"
              type="number"
              min="0.01"
              step="0.01"
              required
            />
          </label>
          <label>
            使用门槛（元）
            <input
              v-model.number="couponForm.minimum"
              type="number"
              min="0"
              step="0.01"
              required
            />
          </label>
        </div>
        <div class="form-row">
          <label>
            所需积分
            <input
              v-model.number="couponForm.pointsCost"
              type="number"
              min="1"
              step="1"
              required
            />
          </label>
          <label>
            剩余库存（张）
            <input
              v-model.number="couponForm.remainingStock"
              type="number"
              min="0"
              step="1"
              required
            />
          </label>
        </div>
        <div class="form-row">
          <label>
            每人限兑（张）
            <input
              v-model.number="couponForm.perUserLimit"
              type="number"
              min="1"
              step="1"
              required
            />
          </label>
          <label>
            兑换后有效期（天）
            <input
              v-model.number="couponForm.validDays"
              type="number"
              min="1"
              step="1"
              required
            />
          </label>
        </div>
        <label class="checkbox-label">
          <input v-model="couponForm.enabled" type="checkbox" />
          {{ editingCouponId ? "保存后立即开放兑换" : "创建后立即开放兑换" }}
        </label>
        <p v-if="couponError" class="auth-error" role="alert">
          {{ couponError }}
        </p>
        <div class="form-actions">
          <button
            class="button secondary"
            type="button"
            @click="closeCouponDialog"
          >
            取消
          </button>
          <button
            class="button primary"
            type="submit"
            :disabled="couponBusy || !auth.isStaff"
          >
            {{ couponBusy ? "保存中…" : "保存模板"
            }}<Save :size="15" aria-hidden="true" />
          </button>
        </div>
      </form>
    </dialog>
  </div>
</template>
