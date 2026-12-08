<script setup lang="ts">
import { reactive, ref } from 'vue';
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
    <el-card class="login-card">
      <template #header>
        <div class="login-title">毕业生实习材料管理系统</div>
      </template>
      <el-form label-position="top" @submit.prevent="submit">
        <el-form-item label="账号">
          <el-input v-model="form.username" autocomplete="username" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            autocomplete="current-password"
          />
        </el-form-item>
        <el-alert
          v-if="auth.error"
          type="error"
          :title="auth.error"
          :closable="false"
          class="login-error"
        />
        <el-button type="primary" native-type="submit" :loading="loading" class="login-button">
          登录
        </el-button>
      </el-form>
    </el-card>
  </main>
</template>

<style scoped>
.login-page {
  min-height: 100vh;
  display: grid;
  place-items: center;
  background: #f5f7fa;
  padding: 24px;
}

.login-card {
  width: min(420px, 100%);
}

.login-title {
  text-align: center;
  font-size: 18px;
  font-weight: 600;
}

.login-error {
  margin-bottom: 16px;
}

.login-button {
  width: 100%;
}
</style>
