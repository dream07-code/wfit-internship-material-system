<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue';
import { useRouter } from 'vue-router';
import { materialsApi, NoticeItem } from '../api/materials';

const router = useRouter();
const items = ref<NoticeItem[]>([]);
const total = ref(0);
const loading = ref(false);
const pageState = reactive({ page: 1, pageSize: 20 });
const message = ref('');
const messageType = ref<'success' | 'error'>('success');

async function load() {
  loading.value = true;
  try {
    const result = await materialsApi.listNotices(pageState.page, pageState.pageSize);
    items.value = result.items;
    total.value = result.total;
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '加载消息失败';
  } finally {
    loading.value = false;
  }
}

async function markRead(item: NoticeItem) {
  if (item.readAt) {
    return;
  }
  try {
    const updated = await materialsApi.markNoticeRead(item.id);
    const index = items.value.findIndex(row => row.id === updated.id);
    if (index >= 0) {
      items.value[index] = updated;
    }
    messageType.value = 'success';
    message.value = '已标记为已读';
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '操作失败';
  }
}

function openItem(item: NoticeItem) {
  markRead(item);
  if (item.businessUrl?.startsWith('/')) {
    router.push(item.businessUrl);
  }
}

function changePage(page: number) {
  pageState.page = page;
  load();
}

onMounted(load);
</script>

<template>
  <main class="page-container">
    <div class="toolbar">
      <div>
        <h1 class="page-title">消息中心</h1>
        <p class="page-subtitle">查看材料退回、审核待办和归档提醒。</p>
      </div>
      <a-button :loading="loading" @click="load">刷新</a-button>
    </div>

    <a-alert v-if="message" :type="messageType" :message="message" show-icon class="page-alert" />

    <div class="content-card notice-card">
      <a-spin :spinning="loading">
        <a-list :data-source="items" :locale="{ emptyText: '暂无消息' }">
          <template #renderItem="{ item }">
            <a-list-item class="notice-item" :class="{ unread: !item.readAt }" @click="openItem(item)">
              <a-list-item-meta :title="item.title" :description="item.content">
                <template #avatar>
                  <a-avatar class="notice-avatar">{{ item.readAt ? '读' : '新' }}</a-avatar>
                </template>
              </a-list-item-meta>
              <template #extra>
                <div class="notice-extra">
                  <span>{{ item.createTime }}</span>
                  <a-button v-if="!item.readAt" size="small" type="link" @click.stop="markRead(item)">标记已读</a-button>
                </div>
              </template>
            </a-list-item>
          </template>
        </a-list>
      </a-spin>

      <div class="notice-pagination">
        <a-pagination
          v-model:current="pageState.page"
          :total="total"
          :pageSize="pageState.pageSize"
          :show-total="count => `共 ${count} 条`"
          @change="changePage"
        />
      </div>
    </div>
  </main>
</template>

<style scoped>
.page-alert {
  margin-bottom: 16px;
}

.notice-card {
  padding: 8px 18px 18px;
}

.notice-item {
  cursor: pointer;
  padding: 14px 4px;
  border-bottom: 1px solid #f0f0f0;
}

.notice-item:last-child {
  border-bottom: none;
}

.notice-item.unread :deep(.ant-list-item-meta-title) {
  color: #172F4F;
  font-weight: 650;
}

.notice-avatar {
  background: #E9EEF5;
  color: #1E3A5F;
  font-size: 12px;
}

.notice-extra {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 4px;
  color: #8c8c8c;
  font-size: 12px;
}

.notice-pagination {
  display: flex;
  justify-content: flex-end;
  padding-top: 14px;
}
</style>
