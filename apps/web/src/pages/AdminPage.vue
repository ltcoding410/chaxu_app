<script setup lang="ts">
import { computed, onMounted } from "vue";
import { useRoute } from "vue-router";
import {
  ShoppingBag,
  Coins,
  Coffee,
  ArrowRight,
  Check,
  CircleHelp,
} from "lucide-vue-next";
import { useShop } from "../stores/shop";
import { useAuth } from "../stores/auth";
import { money, orderStatusText, type Order } from "../data/catalog";
const auth = useAuth();
const shop = useShop(),
  route = useRoute();
const tab = computed(() =>
  route.query.tab === "products" ? "products" : "orders",
);
const orders = computed(() => shop.adminOrders);
const products = computed(() => shop.products);
const revenue = computed(() => shop.adminStats.revenue);
const active = computed(() => shop.adminStats.activeCount);
const inSale = computed(() => shop.products.filter((product) => product.available).length);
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
onMounted(() => {
  if (auth.isStaff) void shop.loadAdmin();
});
</script>
<template>
  <div class="standard-page">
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
        >{{ auth.isStaff ? '已验证店员身份。订单、积分与商品状态均保存到服务器，模拟支付不会产生真实扣款。' : '当前为只读浏览，处理订单与管理商品需要店员权限。' }}</span
      >
    </div>
    <div class="stats-grid">
      <article>
        <span>订单实付合计</span><strong>{{ money(revenue) }}</strong
        ><Coins :size="22" aria-hidden="true" />
      </article>
      <article>
        <span>订单总数</span
        ><strong>{{ shop.adminStats.orderCount }}<small>单</small></strong
        ><ShoppingBag :size="22" aria-hidden="true" />
      </article>
      <article>
        <span>待处理订单</span
        ><strong>{{ active }}<small>单</small></strong
        ><Coffee :size="22" aria-hidden="true" />
      </article>
    </div>
    <nav class="category-tabs" aria-label="后台功能">
      <RouterLink to="/admin" :class="{ selected: tab === 'orders' }"
        >订单处理</RouterLink
      ><RouterLink
        to="/admin?tab=products"
        :class="{ selected: tab === 'products' }"
        >商品管理</RouterLink
      >
    </nav>
    <section v-if="tab === 'orders'" class="white-section">
      <div class="section-heading">
        <h2>订单看板</h2>
        <span class="muted">接单 → 制作 → 取餐</span>
      </div>
      <div class="empty-state" v-if="!orders.length">
        <Coffee :size="34" aria-hidden="true" />
        <h3>还没有需要处理的订单</h3>
        <p>顾客下单并完成模拟支付后，订单会出现在这里。</p>
        <RouterLink to="/" class="button secondary"
          >前往顾客端<ArrowRight :size="16" aria-hidden="true"
        /></RouterLink>
      </div>
      <div class="table-scroll" v-else>
        <table>
          <caption class="sr-only">
            门店订单
          </caption>
          <thead>
            <tr>
              <th scope="col">取餐码 / 饮品</th>
              <th scope="col">实付金额</th>
              <th scope="col">订单状态</th>
              <th scope="col">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="o in orders" :key="o.id">
              <td>
                <strong>{{ o.pickupCode }}</strong>
                <p>
                  {{
                    o.items.map((l) => `${l.name} ×${l.quantity}`).join("、")
                  }}
                </p>
                <p v-if="o.customer" class="muted">{{ o.customer }}</p>
              </td>
              <td>{{ money(o.paid) }}</td>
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
                  }}<Check
                    v-if="!canAdvance(o)"
                    :size="15"
                    aria-hidden="true"
                  /><ArrowRight v-else :size="15" aria-hidden="true" />
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>
    <section v-else class="white-section">
      <div class="section-heading">
        <h2>饮品在售管理</h2>
        <span class="muted"
          >{{ inSale }} 款在售</span
        >
      </div>
      <div class="table-scroll">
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
            <tr v-for="p in products" :key="p.id">
              <td>
                <strong>{{ p.name }}</strong>
                <p>{{ p.english }}</p>
              </td>
              <td>{{ p.category }}</td>
              <td>{{ money(p.price) }}</td>
              <td>
                {{ p.available ? "在售" : "已售罄" }}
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
  </div>
</template>
