<script setup lang="ts">
import { computed, reactive, ref } from 'vue';
import schoolLogo from '../../assets/wfit-logo.png';
import { useRoute, useRouter } from 'vue-router';
import { useAuthStore } from '../../stores/auth';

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
    <section class="login-brand">
      <div class="brand-top">
        <div class="school-logo-card">
          <img :src="schoolLogo" alt="潍坊理工学院校徽" />
        </div>
        <h1>毕业生实习<br />材料管理系统</h1>
        <p>材料提交、多级审核、纸电归档、成绩评定与评优申报，在一个清晰的工作台完成。</p>
      </div>
      <div class="brand-bottom">2026 届实习管理 · 系统入口</div>
    </section>

    <section class="login-panel">
      <div class="login-card">
        <a-alert
          v-if="isDemoMode"
          type="warning"
          message="演示环境"
          description="可使用 student01 / teacher01 / college01 / admin01 登录"
          show-icon
          class="demo-alert"
        />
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

        <a-form layout="vertical" @finish="submit">
          <a-form-item label="账号" name="username" for="username">
            <a-input
              id="form_item_username"
              aria-label="账号"
              v-model:value="form.username"
              size="large"
              placeholder="请输入账号"
              autocomplete="username"
            />
          </a-form-item>

          <a-form-item label="密码" name="password" for="password">
            <a-input-password
              id="form_item_password"
              aria-label="密码"
              v-model:value="form.password"
              size="large"
              placeholder="请输入密码"
              autocomplete="current-password"
            />
          </a-form-item>

          <a-button
            type="primary"
            html-type="button"
            @click="submit"
            size="large"
            block
            :loading="loading"
            :auto-insert-space="false"
            class="login-button"
          >
            {{ '登录' }}
          </a-button>
        </a-form>

        <div class="login-footer">
          <span>忘记密码请联系学院管理员</span>
          <span>演示账号见系统说明</span>
        </div>
      </div>
    </section>
  </main>
</template>

<style scoped>
.login-page {
  min-height: calc(100vh - 56px);
  display: grid;
  grid-template-columns: minmax(360px, 1.05fr) minmax(420px, 1fr);
  background: #f5f5f5;
}

.login-brand {
  position: relative;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  padding: 64px 56px;
  overflow: hidden;
  color: #fff;
  background:
    radial-gradient(circle at 85% 15%, rgba(22, 119, 255, .45), transparent 34%),
    linear-gradient(145deg, #001529 0%, #002b57 58%, #003eb8 100%);
}

.login-brand::after {
  content: '';
  position: absolute;
  right: -120px;
  bottom: -150px;
  width: 360px;
  height: 360px;
  border: 54px solid rgba(255, 255, 255, .08);
  border-radius: 50%;
}

.brand-top,
.brand-bottom {
  position: relative;
  z-index: 1;
}

.school-logo-card {
  width: fit-content;
  padding: 10px 14px;
  border-radius: 10px;
  background: #fff;
  box-shadow: 0 10px 24px rgba(0, 0, 0, .14);
}

.school-logo-card img {
  display: block;
  width: min(360px, 62vw);
  height: auto;
}

.brand-school {
  color: #91caff;
  font-size: 13px;
  letter-spacing: .18em;
}

.login-brand h1 {
  margin: 18px 0 0;
  font-size: clamp(34px, 4vw, 54px);
  line-height: 1.18;
  font-weight: 650;
  letter-spacing: -.02em;
}

.login-brand p {
  max-width: 520px;
  margin: 22px 0 0;
  color: #d6e4ff;
  font-size: 15px;
  line-height: 1.8;
}

.brand-bottom {
  color: #8ba3bd;
  font-size: 13px;
}

.login-panel {
  display: grid;
  place-items: center;
  padding: 40px;
}

.login-card {
  width: min(440px, 100%);
  padding: 36px;
  background: #fff;
  border: 1px solid #f0f0f0;
  border-radius: 10px;
  box-shadow: 0 12px 32px rgba(0, 0, 0, .08);
}

.login-heading {
  margin-bottom: 24px;
}

.login-heading h2 {
  margin: 0;
  color: #262626;
  font-size: 28px;
  font-weight: 650;
}

.login-heading p {
  margin: 8px 0 0;
  color: #595959;
}

.demo-alert {
  margin-bottom: 18px;
}

.login-alert {
  margin-bottom: 18px;
}

.login-button {
  margin-top: 4px;
  font-weight: 600;
}

.login-footer {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  margin-top: 18px;
  color: #595959;
  font-size: 12px;
}

@media (max-width: 860px) {
  .login-page {
    grid-template-columns: 1fr;
  }

  .login-brand {
    min-height: 260px;
    padding: 36px 24px;
  }

  .login-brand h1 {
    font-size: 34px;
  }

  .login-panel {
    padding: 24px 16px;
  }

  .login-card {
    padding: 24px;
  }
}
</style>
