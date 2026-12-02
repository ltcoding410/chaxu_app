<script setup lang="ts">
import { computed } from "vue";
import { useRoute, useRouter } from "vue-router";
import { Coffee, ArrowRight, Clock3 } from "lucide-vue-next";
import { useShop } from "../stores/shop";
import { useAuth } from "../stores/auth";
import { money, orderStatusText, type Order } from "../data/catalog";
const auth = useAuth();
const shop = useShop(),
  route = useRoute(),
  router = useRouter();
const filter = computed(() =>
  ["已完成", "进行中", "待取餐"].includes(String(route.query.status))
    ? String(route.query.status)
    : "全部订单",
);
const orders = computed(() =>
  shop.orders.filter(
    (order) =>
      filter.value === "全部订单" ||
      (filter.value === "进行中"
        ? order.status !== "COMPLETED" && order.status !== "CANCELLED"
        : filter.value === "待取餐"
          ? order.status === "READY"
          : order.status === "COMPLETED"),
  ),
);
const datetime = (time: number) =>
  new Intl.DateTimeFormat("zh-CN", {
    month: "long",
    day: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  }).format(time);
const pickupHint = (status: Order["status"]) =>
  status === "READY"
    ? "好茶已备好，请到店取餐"
    : status === "COMPLETED"
      ? "感谢你的喜欢"
      : status === "CANCELLED"
        ? "订单已取消"
        : "预计 10–15 分钟";
async function reorder(order: Order) {
  for (const item of order.items)
    await shop.add({
      key: `${item.productId}-${item.variantId}-${item.optionIds.join("-")}`,
      productId: item.productId,
      variantId: item.variantId,
      optionIds: item.optionIds,
      name: item.name,
      spec: item.spec,
      price: item.price,
    });
  await router.push("/menu");
}
</script>
<template>
  <div class="standard-page">
    <div class="page-heading">
      <p class="eyebrow">你的每一杯好茶</p>
      <h1>我的订单</h1>
      <p>茶香正好，不慌不忙。制作进度在这里查看。</p>
    </div>
    <p v-if="!auth.user" class="guest-notice">登录后查看你的订单，游客可以继续浏览饮品。<RouterLink :to="{ path: '/login', query: { redirect: '/orders' } }">去登录</RouterLink></p>
    <nav class="category-tabs" aria-label="订单状态">
      <RouterLink
        v-for="s in ['全部订单', '进行中', '待取餐', '已完成']"
        :key="s"
        :to="{ query: { status: s === '全部订单' ? undefined : s } }"
        :class="{ selected: filter === s }"
        >{{ s }}</RouterLink
      >
    </nav>
    <section class="white-section empty-state" v-if="!orders.length">
      <Coffee :size="42" :stroke-width="1.3" aria-hidden="true" />
      <h2>
        {{
          shop.orders.length
            ? "这里还没有对应的订单"
            : "第一杯好茶，正等着你"
        }}
      </h2>
      <p>点一杯喜欢的茶，开始今天的好心情。</p>
      <RouterLink to="/" class="button primary"
        >去选一杯<ArrowRight :size="16" aria-hidden="true"
      /></RouterLink>
    </section>
    <article class="order-card" v-for="order in orders" :key="order.id">
      <header>
        <div>
          <h2>{{ shop.selectedStore?.name ?? "茶序 · 城市花园店" }}</h2>
          <p>{{ datetime(order.createdAt) }} · 到店自取</p>
        </div>
        <span class="soft-tag">{{ orderStatusText(order.status) }}</span>
      </header>
      <div class="order-body">
        <div class="pickup-number">
          <span>取餐码</span><strong>{{ order.pickupCode }}</strong
          ><small
            ><Clock3 :size="13" aria-hidden="true" />{{
              pickupHint(order.status)
            }}</small
          >
        </div>
        <div class="order-items">
          <div v-for="(line, index) in order.items" :key="index">
            <div>
              <h3>
                {{ line.name }} <span>× {{ line.quantity }}</span>
              </h3>
              <p>{{ line.spec }}</p>
            </div>
            <strong>{{ money(line.price * line.quantity) }}</strong>
          </div>
        </div>
      </div>
      <footer>
        <span
          >本次获得 <strong>{{ order.earned }}</strong> 积分 ·
          模拟支付订单</span
        >
        <div>
          <span v-if="order.discount">已优惠 {{ money(order.discount) }}</span
          >实付 <strong>{{ money(order.paid) }}</strong
          ><button class="text-button" @click="reorder(order)">
            再来一单
          </button>
        </div>
      </footer>
    </article>
  </div>
</template>
