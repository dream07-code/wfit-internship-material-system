import { defineStore } from 'pinia';
import { materialsApi, NoticeItem } from '../api/materials';

interface NoticeState {
  items: NoticeItem[];
  total: number;
  loading: boolean;
}

export const useNoticeStore = defineStore('notice', {
  state: (): NoticeState => ({
    items: [],
    total: 0,
    loading: false,
  }),
  getters: {
    unreadCount: state => state.items.filter(item => !item.readAt).length,
  },
  actions: {
    async fetch(): Promise<void> {
      this.loading = true;
      try {
        const page = await materialsApi.listNotices(1, 50);
        this.items = page.items;
        this.total = page.total;
      } catch {
        // 通知加载失败不阻塞主界面，用户可稍后重试。
      } finally {
        this.loading = false;
      }
    },

    async markRead(id: number): Promise<void> {
      await materialsApi.markNoticeRead(id);
      const item = this.items.find(notice => notice.id === id);
      if (item) {
        item.readAt = new Date().toISOString();
      }
    },
  },
});
