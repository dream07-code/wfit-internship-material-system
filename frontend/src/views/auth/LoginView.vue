<script setup lang="ts">
import { computed, reactive, ref } from 'vue';
import schoolLogo from '../../assets/wfit-logo.png';
import { useRoute, useRouter } from 'vue-router';
import { useAuthStore } from '../../stores/auth';
import UFloatingInput from '../../components/uiverse/UFloatingInput.vue';
import UGlassCard from '../../components/uiverse/UGlassCard.vue';
import UGradientButton from '../../components/uiverse/UGradientButton.vue';
import UOrbitLoader from '../../components/uiverse/UOrbitLoader.vue';

const auth = useAuthStore();
const router = useRouter();
const route = useRoute();
const form = reactive({
  username: '',
  password: '',
});
const loading = ref(false);

const errorMessage = computed(() => auth.error);
const isDemoMode = import.meta.env.VITE_DEMO_MODE !== 'false';

async function submit() {
  loading.value = true;
  try {
    const success = await auth.login(form.username, form.password);
    if (success) {
      const redirect = typeof route.query.redirect === 'string'
        ? route.query.redirect
        : auth.homePath();
      await router.replace(redirect);
    }
  } finally {
    loading.value = false;
  }
}
</script>

<template>
  <main class="login-page">
    <div class="aurora-layer" aria-hidden="true">
      <span class="aurora-orb orb-one"></span>
      <span class="aurora-orb orb-two"></span>
      <span class="grid-plane"></span>
      <span class="comet comet-one"></span>
      <span class="comet comet-two"></span>
    </div>

    <section class="login-hero">
      <div class="hero-top">
        <div class="logo-orbit">
          <span class="orbit-ring ring-one" aria-hidden="true"></span>
          <span class="orbit-ring ring-two" aria-hidden="true"></span>
          <span class="orbit-node node-one" aria-hidden="true"></span>
          <span class="orbit-node node-two" aria-hidden="true"></span>
          <div class="school-logo-card">
            <img :src="schoolLogo" alt="潍坊理工学院校徽" />
          </div>
        </div>

        <div class="hero-copy">
          <div class="eyebrow">
            <span class="signal-dot" aria-hidden="true"></span>
            WEIFANG INSTITUTE OF TECHNOLOGY
          </div>
          <h1>毕业生实习<br /><em>材料管理系统</em></h1>
          <p>材料提交、多级审核、纸电归档、成绩评定与评优申报，在一个清晰的工作台完成。</p>

          <div class="hero-metrics" aria-label="系统概览">
            <div class="hero-metric">
              <strong>04</strong>
              <span>角色工作台</span>
            </div>
            <div class="hero-metric">
              <strong>07</strong>
              <span>材料类型</span>
            </div>
            <div class="hero-metric">
              <strong>01</strong>
              <span>统一审核链</span>
            </div>
          </div>
        </div>
      </div>

      <div class="hero-bottom">
        <span>2026 届实习管理 · 系统入口</span>
        <span class="system-state"><i aria-hidden="true"></i> SYSTEM READY</span>
      </div>
    </section>

    <section class="login-panel">
      <UGlassCard tone="cyan" glow class="login-card">
        <div class="panel-kicker">SECURE ACCESS / CONTROL CENTER</div>

        <div v-if="isDemoMode" class="demo-signal">
          <UOrbitLoader label="DEMO READY" />
          <div>
            <strong>演示环境</strong>
            <p>可使用 student01 / teacher01 / college01 / admin01 登录</p>
          </div>
        </div>

        <div class="login-heading">
          <h2>欢迎回来</h2>
          <p>请使用学校分配的账号登录</p>
        </div>

        <a-alert
          v-if="errorMessage"
          type="error"
          :message="errorMessage"
          show-icon
          class="login-alert"
        />

        <form class="login-form" @submit.prevent="submit">
          <UFloatingInput
            id="form_item_username"
            v-model="form.username"
            label="账号"
            placeholder="请输入账号"
            autocomplete="username"
          />
          <UFloatingInput
            id="form_item_password"
            v-model="form.password"
            label="密码"
            type="password"
            placeholder="请输入密码"
            autocomplete="current-password"
          />

          <UGradientButton
            class="login-button"
            type="submit"
            block
            :loading="loading"
          >
            登 录
          </UGradientButton>
        </form>

        <UOrbitLoader v-if="loading" class="auth-loader" label="身份校验中" />

        <div class="login-footer">
          <span>忘记密码请联系学院管理员</span>
          <span>演示账号见系统说明</span>
        </div>
      </UGlassCard>
    </section>
  </main>
</template>

<style scoped>
.login-page {
  position: relative;
  isolation: isolate;
  display: grid;
  min-height: 100vh;
  grid-template-columns: minmax(420px, 1.1fr) minmax(430px, .9fr);
  overflow: hidden;
  background:
    radial-gradient(circle at 20% 18%, rgba(80, 210, 255, .18), transparent 30%),
    radial-gradient(circle at 84% 10%, rgba(255, 202, 92, .13), transparent 24%),
    linear-gradient(145deg, #04101E 0%, #081C31 48%, #05111F 100%);
}

.aurora-layer {
  position: absolute;
  inset: 0;
  z-index: -1;
  overflow: hidden;
  pointer-events: none;
}

.aurora-orb {
  position: absolute;
  border-radius: 50%;
  filter: blur(2px);
}

.orb-one {
  width: 520px;
  height: 520px;
  left: -180px;
  top: -210px;
  background: radial-gradient(circle, rgba(63, 210, 255, .2), transparent 67%);
}

.orb-two {
  width: 420px;
  height: 420px;
  right: -130px;
  bottom: -190px;
  background: radial-gradient(circle, rgba(255, 199, 92, .17), transparent 68%);
}

.grid-plane {
  position: absolute;
  left: -10%;
  right: -10%;
  bottom: -26%;
  height: 62%;
  opacity: .18;
  transform: perspective(540px) rotateX(62deg);
  transform-origin: center top;
  background-image:
    linear-gradient(rgba(115, 213, 255, .22) 1px, transparent 1px),
    linear-gradient(90deg, rgba(115, 213, 255, .22) 1px, transparent 1px);
  background-size: 58px 58px;
  mask-image: linear-gradient(to bottom, transparent, #000 25%, transparent 100%);
}

.comet {
  position: absolute;
  width: 180px;
  height: 1px;
  background: linear-gradient(90deg, transparent, rgba(118, 231, 255, .8), transparent);
  transform: rotate(-18deg);
  animation: comet-slide 8s linear infinite;
}

.comet-one {
  top: 22%;
  left: 42%;
}

.comet-two {
  top: 63%;
  left: 18%;
  width: 120px;
  animation-delay: -3.5s;
  animation-duration: 10s;
}

.login-hero {
  position: relative;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  padding: 54px 58px 36px;
  color: #F5FBFF;
}

.hero-top {
  display: grid;
  grid-template-columns: 230px minmax(0, 1fr);
  align-items: center;
  gap: 34px;
  max-width: 840px;
}

.logo-orbit {
  position: relative;
  display: grid;
  width: 230px;
  height: 230px;
  place-items: center;
}

.orbit-ring {
  position: absolute;
  border-radius: 50%;
  border: 1px solid rgba(117, 224, 255, .32);
}

.ring-one {
  inset: 5px;
  box-shadow: 0 0 44px rgba(83, 227, 255, .16);
  animation: slow-spin 18s linear infinite;
}

.ring-two {
  inset: 28px;
  border-color: rgba(255, 211, 122, .28);
  border-style: dashed;
  animation: reverse-spin 14s linear infinite;
}

.orbit-node {
  position: absolute;
  width: 11px;
  height: 11px;
  border-radius: 50%;
  background: var(--u-cyan);
  box-shadow: 0 0 18px rgba(83, 227, 255, .9);
}

.node-one {
  top: 15px;
  left: 52%;
}

.node-two {
  right: 12px;
  bottom: 52px;
  background: var(--u-gold);
  box-shadow: 0 0 18px rgba(255, 211, 122, .9);
}

.school-logo-card {
  position: relative;
  z-index: 1;
  width: 176px;
  padding: 13px 15px;
  border: 1px solid rgba(255, 255, 255, .25);
  border-radius: 20px;
  background: rgba(255, 255, 255, .95);
  box-shadow:
    0 26px 62px rgba(0, 0, 0, .32),
    0 0 42px rgba(83, 227, 255, .18);
  transform: rotate(-2deg);
}

.school-logo-card img {
  display: block;
  width: 100%;
  height: auto;
}

.hero-copy {
  max-width: 580px;
}

.eyebrow {
  display: inline-flex;
  align-items: center;
  gap: 9px;
  color: #8CEBFF;
  font-size: 11px;
  font-weight: 850;
  letter-spacing: .18em;
}

.signal-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: var(--u-mint);
  box-shadow: 0 0 16px rgba(101, 239, 182, .9);
}

.login-hero h1 {
  margin: 18px 0 0;
  font-size: clamp(44px, 5vw, 72px);
  line-height: 1.02;
  letter-spacing: -.055em;
  font-weight: 900;
}

.login-hero h1 em {
  color: transparent;
  font-style: normal;
  background: linear-gradient(115deg, #EAFBFF 10%, #5DE5FF 52%, #FFD37A 100%);
  -webkit-background-clip: text;
  background-clip: text;
  filter: drop-shadow(0 12px 30px rgba(83, 227, 255, .16));
}

.login-hero p {
  max-width: 540px;
  margin: 22px 0 0;
  color: #A9C7DB;
  font-size: 16px;
  line-height: 1.85;
}

.hero-metrics {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
  margin-top: 30px;
}

.hero-metric {
  padding: 14px 15px;
  border: 1px solid rgba(140, 211, 238, .18);
  border-radius: 15px;
  background: rgba(255, 255, 255, .055);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, .08);
}

.hero-metric strong {
  display: block;
  color: #F3FBFF;
  font-size: 26px;
  line-height: 1;
}

.hero-metric span {
  display: block;
  margin-top: 7px;
  color: #7E9DB4;
  font-size: 11px;
  letter-spacing: .12em;
}

.hero-bottom {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  color: #708FA6;
  font-size: 12px;
  letter-spacing: .12em;
}

.system-state {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  color: #8CEBFF;
}

.system-state i {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--u-mint);
  box-shadow: 0 0 14px rgba(101, 239, 182, .8);
}

.login-panel {
  display: grid;
  place-items: center;
  padding: 44px;
}

.login-card {
  width: min(500px, 100%);
  padding: 34px;
}

.panel-kicker {
  margin-bottom: 20px;
  color: #87E7FF;
  font-size: 11px;
  font-weight: 850;
  letter-spacing: .18em;
}

.demo-signal {
  display: flex;
  align-items: flex-start;
  gap: 13px;
  margin-bottom: 22px;
  padding: 15px 16px;
  border: 1px solid rgba(255, 211, 122, .24);
  border-radius: 16px;
  background: rgba(255, 211, 122, .09);
}

.demo-signal strong {
  color: #FFE6AF;
  font-size: 13px;
}

.demo-signal p {
  margin: 4px 0 0;
  color: #C6B58E;
  font-size: 12px;
  line-height: 1.65;
}

.login-heading {
  margin-bottom: 22px;
}

.login-heading h2 {
  margin: 0;
  color: #F2FAFF;
  font-size: 31px;
  letter-spacing: -.035em;
}

.login-heading p {
  margin: 7px 0 0;
  color: #8FA9BF;
}

.login-alert {
  margin-bottom: 18px;
}

.login-form {
  display: grid;
  gap: 14px;
}

.login-button {
  margin-top: 8px;
}

.auth-loader {
  margin: 16px auto 0;
  justify-content: center;
}

.login-footer {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  margin-top: 22px;
  color: #6F8CA3;
  font-size: 11px;
}

@keyframes slow-spin {
  to { transform: rotate(360deg); }
}

@keyframes reverse-spin {
  to { transform: rotate(-360deg); }
}

@keyframes comet-slide {
  0% { opacity: 0; transform: translateX(-120px) rotate(-18deg); }
  15% { opacity: 1; }
  85% { opacity: 1; }
  100% { opacity: 0; transform: translateX(220px) rotate(-18deg); }
}

@media (max-width: 1020px) {
  .login-page {
    grid-template-columns: 1fr;
  }

  .login-hero {
    min-height: 520px;
    padding: 38px 34px 28px;
  }

  .hero-top {
    grid-template-columns: 190px minmax(0, 1fr);
  }

  .logo-orbit {
    width: 190px;
    height: 190px;
  }

  .school-logo-card {
    width: 152px;
  }

  .login-panel {
    padding: 28px 18px 46px;
  }
}

@media (max-width: 640px) {
  .login-hero {
    min-height: 580px;
    padding: 28px 20px 22px;
  }

  .hero-top {
    grid-template-columns: 1fr;
    gap: 22px;
  }

  .logo-orbit {
    width: 168px;
    height: 168px;
  }

  .school-logo-card {
    width: 142px;
  }

  .login-hero h1 {
    font-size: clamp(39px, 12vw, 52px);
  }

  .hero-metrics {
    grid-template-columns: 1fr;
  }

  .hero-metric {
    display: flex;
    align-items: center;
    gap: 12px;
  }

  .hero-metric span {
    margin-top: 0;
  }

  .hero-bottom {
    align-items: flex-start;
    flex-direction: column;
  }

  .login-card {
    padding: 25px 20px;
  }

  .login-footer {
    align-items: flex-start;
    flex-direction: column;
  }
}

@media (prefers-reduced-motion: reduce) {
  .ring-one,
  .ring-two,
  .comet {
    animation: none;
  }
}
</style>