<script setup lang="ts">
import { computed } from "vue";
import { Leaf, ArrowRight, Ticket, Gift } from "lucide-vue-next";
import { useShop } from "../stores/shop";
import { useAuth } from "../stores/auth";
import {
  minimumText,
  money,
  type Coupon,
  type CouponTemplate,
} from "../data/catalog";
const auth = useAuth();
const shop = useShop();
const date = (time: number) =>
  new Intl.DateTimeFormat("zh-CN", { month: "2-digit", day: "2-digit" }).format(
    time,
  );
const templates = computed(() => shop.templates);
const coupons = computed(() => shop.coupons);
const countFor = (id: number) =>
  shop.coupons.filter((coupon) => coupon.templateId === id).length;
const canRedeem = (template: CouponTemplate) =>
  shop.points >= template.pointsCost &&
  countFor(template.id) < template.perUserLimit &&
  template.remainingStock > 0;
function buttonText(template: CouponTemplate) {
  if (!auth.user) return "登录后兑换";
  if (template.remainingStock <= 0) return "已兑完";
  if (countFor(template.id) >= template.perUserLimit) return "已达兑换上限";
  if (shop.points < template.pointsCost) return "积分不足";
  return "立即兑换";
}
const statusText = (coupon: Coupon) =>
  ({
    AVAILABLE: "可使用",
    LOCKED: "使用中",
    USED: "已使用",
    EXPIRED: "已过期",
  })[coupon.status];
</script>
<template>
  <div class="standard-page">
    <div class="page-heading">
      <p class="eyebrow">每一杯，都算数</p>
      <h1>我的茶序时光</h1>
      <p>把日常的小喜欢，攒成下一次的小确幸。</p>
    </div>
    <p v-if="!auth.user" class="guest-notice">游客可以查看会员权益，<RouterLink :to="{ path: '/login', query: { redirect: '/member' } }">登录后兑换好礼</RouterLink>。</p>
    <section class="member-banner">
      <div>
        <div class="member-welcome">
          <Leaf :size="23" aria-hidden="true" />茶序体验会员
        </div>
        <h2>好茶常伴，心意常在。</h2>
        <p>实付每满 1 元积 1 分，让喜欢多一点回馈。</p>
      </div>
      <div class="member-points">
        <span>可用积分</span><strong>{{ shop.points }}</strong
        ><span>我的优惠券 {{ shop.availableCoupons.length }} 张</span>
      </div>
    </section>
    <section>
      <div class="section-heading">
        <div>
          <p class="eyebrow">一份积分，一份心意</p>
          <h2>积分兑好礼</h2>
        </div>
        <Gift :size="23" aria-hidden="true" />
      </div>
      <div class="coupon-grid">
        <article v-for="t in templates" :key="t.id" class="coupon-card">
          <div class="coupon-amount">
            <small>¥</small>{{ t.discount / 100
            }}<span>{{ minimumText(t.minimum) }}</span>
          </div>
          <div class="coupon-content">
            <h3>{{ t.name }}</h3>
            <p>兑换后 {{ t.validDays }} 天内有效 · 每单限用一张</p>
            <div>
              <strong>{{ t.pointsCost }} <small>积分</small></strong
              ><button
                class="button secondary"
                :disabled="!!auth.user && !canRedeem(t)"
                @click="shop.redeem(t.id)"
              >
                {{ buttonText(t) }}<ArrowRight :size="15" aria-hidden="true" />
              </button>
            </div>
          </div>
        </article>
      </div>
      <p class="section-note">
        每种券的兑换上限以卡面为准；兑换后不退积分，券过期不返还。以上规则由服务端校验。
      </p>
    </section>
    <div class="member-detail-grid">
      <section class="white-section" id="coupons">
        <div class="section-heading">
          <h2>我的券包</h2>
          <Ticket :size="20" aria-hidden="true" />
        </div>
        <div v-if="!coupons.length" class="empty-state compact">
          <Ticket :size="30" aria-hidden="true" />
          <h3>下一杯的优惠，在这里等你</h3>
          <p>用上方积分兑换一张优惠券吧。</p>
        </div>
        <article class="wallet-row" v-for="c in coupons" :key="c.id">
          <span class="wallet-value">{{ money(c.discount) }}</span>
          <div>
            <h3>{{ c.name }}</h3>
            <p>{{ minimumText(c.minimum) }} · {{ date(c.expiresAt) }} 到期</p>
          </div>
          <span class="soft-tag">{{ statusText(c) }}</span>
        </article>
      </section>
      <section class="white-section" id="points">
        <div class="section-heading">
          <h2>积分足迹</h2>
          <span class="muted">{{ shop.ledger.length }} 笔</span>
        </div>
        <div class="ledger-row" v-for="l in shop.ledger" :key="l.id">
          <div>
            <h3>{{ l.label }}</h3>
            <p>{{ date(l.time) }}</p>
          </div>
          <strong :class="{ positive: l.amount > 0 }"
            >{{ l.amount > 0 ? "+" : "" }}{{ l.amount }}</strong
          >
        </div>
      </section>
    </div>
  </div>
</template>
