<script setup lang="ts">
import { computed } from "vue";
import {
  ArrowRight,
  ArrowUpRight,
  MapPin,
  Plus,
  ShoppingBag,
  Sparkles,
} from "lucide-vue-next";
import { money, type Product, type ProductOption } from "../data/catalog";
import TeaCup from "../components/TeaCup.vue";
import { useShop } from "../stores/shop";
const shop = useShop();
const featured = computed(
  () => shop.products.find((product) => product.badge && product.available) ?? shop.products[0],
);
const hot = computed(() =>
  [...shop.products]
    .filter((product) => product.available)
    .sort((a, b) => Number(!!b.badge) - Number(!!a.badge))
    .slice(0, 4),
);
const startOrder = computed(() => (shop.selectedStore ? "/menu" : "/stores"));
const bagLink = computed(() => (shop.selectedStore ? "/menu#shopping-bag" : "/stores"));
const preferred: Record<string, string> = {
  温度: "正常冰",
  甜度: "五分糖",
  加料: "不加料",
};
function quickAdd(product: Product) {
  const variant = product.variants[0];
  if (!variant) return;
  const picked: ProductOption[] = [];
  for (const group of new Set(product.options.map((option) => option.group))) {
    const option =
      product.options.find((item) => item.group === group && item.name === preferred[group]) ??
      product.options.find((item) => item.group === group);
    if (option) picked.push(option);
  }
  const price = variant.price + picked.reduce((sum, option) => sum + option.price, 0);
  void shop.add({
    key: `${product.id}-${variant.id}-${picked
      .map((option) => option.id)
      .sort((a, b) => a - b)
      .join("-")}`,
    productId: product.id,
    variantId: variant.id,
    optionIds: picked.map((option) => option.id),
    name: product.name,
    spec: [variant.name, ...picked.map((option) => option.name)].filter(Boolean).join(" / "),
    price,
  });
}
</script>
<template>
  <div class="home-page">
    <section class="home-hero">
      <div class="home-hero-copy">
        <span class="season-label"
          ><Sparkles :size="14" aria-hidden="true" /> 今日好茶 · 现点现萃</span
        >
        <h1>简单选一杯，<br />让日常有点甜。</h1>
        <p>
          {{
            shop.selectedStore
              ? `${shop.selectedStore.name} · 到店自取`
              : "选一家最近的门店，到店自取更省心。"
          }}
        </p>
        <div class="home-hero-actions">
          <RouterLink :to="startOrder" class="button primary home-cta"
            >开始点单<ArrowRight :size="17" aria-hidden="true"
          /></RouterLink>
          <RouterLink to="/stores" class="home-store-link">
            <MapPin :size="15" aria-hidden="true" />{{
              shop.selectedStore ? "更换门店" : "选择门店"
            }}
          </RouterLink>
        </div>
        <div class="home-benefits">
          <span>真茶真奶</span><span>现点现做</span><span>约 10 分钟</span>
        </div>
      </div>
      <div class="home-hero-art" aria-hidden="true">
        <span class="home-hero-round"></span>
        <TeaCup
          :tone="featured?.tone ?? 'gardenia'"
          :tea="featured?.tea ?? '#c7cd9e'"
        />
        <span class="home-hero-price" v-if="featured"
          >{{ featured.name }} · {{ money(featured.price) }} 起</span
        >
      </div>
    </section>

    <nav class="home-categories" aria-label="快速选品">
      <RouterLink to="/menu">全部饮品</RouterLink>
      <RouterLink :to="{ path: '/menu', query: { category: '人气推荐' } }"
        >人气推荐</RouterLink
      >
      <RouterLink
        v-for="category in shop.categories"
        :key="category.id"
        :to="{ path: '/menu', query: { category: category.name } }"
        >{{ category.name }}</RouterLink
      >
    </nav>

    <section class="home-hot" aria-labelledby="home-hot-title">
      <div class="section-heading">
        <div>
          <p class="eyebrow">大家都在喝</p>
          <h2 id="home-hot-title">人气热卖</h2>
        </div>
        <RouterLink to="/menu" class="home-more"
          >全部饮品<ArrowUpRight :size="15" aria-hidden="true"
        /></RouterLink>
      </div>
      <div v-if="hot.length" class="home-product-grid">
        <article v-for="product in hot" :key="product.id" class="home-product">
          <RouterLink
            :to="{ path: '/menu', query: { q: product.name } }"
            class="home-product-art"
          >
            <TeaCup :tone="product.tone" :tea="product.tea" />
            <span class="product-badge" v-if="product.badge">{{
              product.badge
            }}</span>
          </RouterLink>
          <div class="home-product-info">
            <RouterLink
              :to="{ path: '/menu', query: { q: product.name } }"
              class="home-product-name"
              >{{ product.name }}</RouterLink
            >
            <p>{{ product.english }}</p>
            <div class="home-product-bottom">
              <strong>{{ money(product.price) }}<small>起</small></strong>
              <button
                class="add-button"
                :aria-label="`快速加入${product.name}`"
                @click="quickAdd(product)"
              >
                <Plus :size="19" aria-hidden="true" />
              </button>
            </div>
          </div>
        </article>
      </div>
      <p v-else class="home-loading">好茶正在准备中，稍等片刻。</p>
    </section>

    <RouterLink v-if="shop.count" :to="bagLink" class="home-cart-bar">
      <ShoppingBag :size="19" aria-hidden="true" />
      <span>{{ shop.count }} 杯 · {{ money(shop.total) }}</span>
      <strong>{{ shop.selectedStore ? "去结算" : "先选门店" }}</strong>
      <ArrowRight :size="16" aria-hidden="true" />
    </RouterLink>
  </div>
</template>
