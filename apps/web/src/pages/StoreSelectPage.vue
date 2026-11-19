<script setup lang="ts">
import { onMounted } from "vue";
import { useRouter } from "vue-router";
import { Check, Clock3, LocateFixed, MapPin, RefreshCw } from "lucide-vue-next";
import { distanceText, storeStatusText, type StoreInfo } from "../data/catalog";
import { useShop } from "../stores/shop";
const shop = useShop(),
  router = useRouter();
function enter(store: StoreInfo) {
  shop.selectStore(store);
  router.push("/menu");
}
onMounted(() => void shop.loadStores());
</script>
<template>
  <div class="store-page">
    <section class="store-hero">
      <div class="store-hero-copy">
        <span class="season-label"
          ><LocateFixed :size="14" aria-hidden="true" /> 门店选择 · 就近取茶</span
        >
        <h1>先选一家门店，<br />再为你现萃。</h1>
        <p>开启定位后，门店会按离你的距离由近到远排列；<br />不开定位也没关系，按默认顺序照常选店。</p>
        <div class="store-location" role="status">
          <template v-if="shop.locating">
            <span class="status-dot pulse"></span>正在获取你的位置…
          </template>
          <template v-else-if="shop.located">
            <span class="status-dot"></span>已按距离由近到远排序
          </template>
          <template v-else>
            <span class="status-dot muted"></span>未获取到定位，按默认顺序展示
          </template>
        </div>
      </div>
      <div class="store-hero-art" aria-hidden="true">
        <span class="store-hero-round"></span>
        <span class="store-hero-calligraphy">近水<br />知茶</span>
        <span class="store-hero-stamp">五店<br />可选</span>
      </div>
    </section>
    <section class="store-section" aria-labelledby="store-heading">
      <div class="section-heading">
        <div>
          <p class="eyebrow">附近门店</p>
          <h2 id="store-heading">今天想在哪家店取茶？</h2>
        </div>
        <button class="button secondary store-refresh" :disabled="shop.locating" @click="shop.loadStores()">
          <RefreshCw :size="15" aria-hidden="true" />{{ shop.locating ? "定位中…" : "重新定位" }}
        </button>
      </div>
      <div v-if="!shop.located && !shop.locating" class="store-notice">
        无法获取你的位置，已按默认顺序展示门店；也可以允许定位后重新排序。
      </div>
      <div v-if="shop.stores.length" class="store-grid">
        <article
          v-for="store in shop.stores"
          :key="store.id"
          class="store-card"
          :class="{ 'store-card-current': shop.selectedStore?.id === store.id }"
        >
          <div class="store-card-head">
            <h3>{{ store.name }}</h3>
            <span class="soft-tag store-status">{{ storeStatusText(store.status) }}</span>
          </div>
          <p class="store-address"><MapPin :size="14" aria-hidden="true" />{{ store.address }}</p>
          <div class="store-meta">
            <span><Clock3 :size="14" aria-hidden="true" />{{ store.openTime }}–{{ store.closeTime }}</span>
            <span class="store-distance">{{ distanceText(store.distanceMeters) }}</span>
          </div>
          <div class="store-card-footer">
            <span v-if="shop.selectedStore?.id === store.id" class="store-current-label">
              <Check :size="14" aria-hidden="true" />当前门店
            </span>
            <button class="button primary" @click="enter(store)">
              {{ shop.selectedStore?.id === store.id ? "继续点单" : "选择这家门店" }}
            </button>
          </div>
        </article>
      </div>
      <div v-else-if="!shop.locating" class="empty-state">
        <MapPin :size="30" aria-hidden="true" />
        <h3>门店列表暂时没有加载出来</h3>
        <p>请确认后端已启动，稍后重试。</p>
        <button class="button secondary" @click="shop.loadStores()">重新加载</button>
      </div>
    </section>
  </div>
</template>
