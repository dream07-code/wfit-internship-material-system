<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import { advancedApi, ScoreInputPayload, ScoreItem } from '../api/advanced';
import { useAuthStore } from '../stores/auth';

const auth = useAuthStore();
const scores = ref<ScoreItem[]>([]);
const loading = ref(false);
const message = ref('');
const messageType = ref<'success' | 'error'>('success');
const inputModalOpen = ref(false);
const reviewModalOpen = ref(false);
const submitting = ref(false);
const target = ref<ScoreItem | null>(null);
const reviewForm = ref({
  decision: 'APPROVED' as 'APPROVED' | 'RETURNED',
  comment: '',
});
const inputForm = reactive({
  studentId: null as number | null,
  batchId: null as number | null,
  processScore: 85,
  materialScore: 85,
  defenseScore: 85,
});

const role = computed(() => auth.user?.primaryRole ?? '');
const canInput = computed(() => role.value === 'TEACHER');
const canReview = computed(() => role.value === 'COLLEGE_ADMIN' || role.value === 'SCHOOL_ADMIN');
const canPublish = computed(() => role.value === 'SCHOOL_ADMIN');

async function load() {
  loading.value = true;
  try {
    const page = await advancedApi.listScores(1, 200);
    scores.value = page.items;
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '加载成绩失败';
  } finally {
    loading.value = false;
  }
}

function openInput() {
  const first = scores.value[0];
  inputForm.studentId = first?.studentId ?? null;
  inputForm.batchId = first?.batchId ?? null;
  inputForm.processScore = Number(first?.processScore ?? 85);
  inputForm.materialScore = Number(first?.materialScore ?? 85);
  inputForm.defenseScore = Number(first?.defenseScore ?? 85);
  inputModalOpen.value = true;
}

function openReview(item: ScoreItem) {
  target.value = item;
  reviewForm.value = { decision: 'APPROVED', comment: '' };
  reviewModalOpen.value = true;
}

async function submitInput() {
  if (inputForm.studentId == null || inputForm.batchId == null) {
    messageType.value = 'error';
    message.value = '请选择学生和批次';
    return;
  }
  submitting.value = true;
  try {
    const payload: ScoreInputPayload = {
      studentId: inputForm.studentId,
      batchId: inputForm.batchId,
      processScore: Number(inputForm.processScore),
      materialScore: Number(inputForm.materialScore),
      defenseScore: Number(inputForm.defenseScore),
    };
    await advancedApi.inputScore(payload);
    inputModalOpen.value = false;
    messageType.value = 'success';
    message.value = '成绩已录入';
    await load();
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '录入成绩失败';
  } finally {
    submitting.value = false;
  }
}

async function submitReview() {
  if (!target.value) return;
  submitting.value = true;
  try {
    await advancedApi.reviewScore(target.value.id, role.value === 'COLLEGE_ADMIN' ? 'college' : 'school', {
      decision: reviewForm.value.decision,
      comment: reviewForm.value.comment,
    });
    reviewModalOpen.value = false;
    messageType.value = 'success';
    message.value = '成绩复核已提交';
    await load();
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '成绩复核失败';
  } finally {
    submitting.value = false;
  }
}

async function publish(item: ScoreItem) {
  submitting.value = true;
  try {
    await advancedApi.publishScore(item.id);
    messageType.value = 'success';
    message.value = '成绩已发布';
    await load();
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '发布成绩失败';
  } finally {
    submitting.value = false;
  }
}

onMounted(load);
</script>

<template>
  <main class="page-container">
    <div class="toolbar">
      <div>
        <h1 class="page-title">成绩管理</h1>
        <p class="page-subtitle">录入过程、材料、答辩成绩，完成学院复核、学校复核与发布。</p>
      </div>
      <a-button v-if="canInput" type="primary" @click="openInput">录入成绩</a-button>
    </div>

    <a-alert v-if="message" :type="messageType" :message="message" show-icon class="page-alert" />

    <div class="content-card">
      <a-table
        :columns="[
          { title: '学生', dataIndex: 'studentName', width: 120 },
          { title: '学号', dataIndex: 'studentNo', width: 130 },
          { title: '批次', dataIndex: 'batchName', width: 150 },
          { title: '过程分', dataIndex: 'processScore', width: 90 },
          { title: '材料分', dataIndex: 'materialScore', width: 90 },
          { title: '答辩分', dataIndex: 'defenseScore', width: 90 },
          { title: '总分', dataIndex: 'totalScore', width: 90 },
          { title: '等级', dataIndex: 'scoreLevel', width: 90 },
          { title: '学院状态', dataIndex: 'collegeStatus', width: 110 },
          { title: '学校状态', dataIndex: 'schoolStatus', width: 110 },
          { title: '发布', dataIndex: 'publishStatus', width: 100 },
          { title: '操作', key: 'action', width: 160 },
        ]"
        :data-source="scores"
        :loading="loading"
        row-key="id"
        :pagination="false"
        scroll-x="1400"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'action'">
            <a-button
              v-if="canReview && record.publishStatus !== 'PUBLISHED'"
              type="link"
              size="small"
              @click="openReview(record as ScoreItem)"
            >
              复核
            </a-button>
            <a-button
              v-if="canPublish && record.collegeStatus === 'APPROVED' && record.schoolStatus === 'APPROVED' && record.publishStatus !== 'PUBLISHED'"
              type="link"
              size="small"
              :loading="submitting"
              @click="publish(record as ScoreItem)"
            >
              发布
            </a-button>
            <span v-if="record.publishStatus === 'PUBLISHED'" class="page-subtitle">已发布</span>
          </template>
          <template v-else-if="column.dataIndex === 'collegeStatus' || column.dataIndex === 'schoolStatus'">
            <a-tag :color="record[column.dataIndex] === 'APPROVED' ? 'green' : record[column.dataIndex] === 'RETURNED' ? 'red' : 'orange'">
              {{ record[column.dataIndex] }}
            </a-tag>
          </template>
          <template v-else-if="column.dataIndex === 'publishStatus'">
            <a-tag :color="record.publishStatus === 'PUBLISHED' ? 'green' : 'default'">
              {{ record.publishStatus }}
            </a-tag>
          </template>
        </template>
      </a-table>
      <a-empty v-if="!loading && !scores.length" description="暂无成绩记录" />
    </div>

    <a-modal v-model:open="inputModalOpen" title="录入成绩" :confirm-loading="submitting" ok-text="保存成绩" @ok="submitInput">
      <a-form layout="vertical">
        <div class="form-grid">
          <a-form-item label="学生 ID" required>
            <a-input-number v-model:value="inputForm.studentId" :min="1" style="width: 100%" />
          </a-form-item>
          <a-form-item label="批次 ID" required>
            <a-input-number v-model:value="inputForm.batchId" :min="1" style="width: 100%" />
          </a-form-item>
          <a-form-item label="过程表现（0-100）">
            <a-input-number v-model:value="inputForm.processScore" :min="0" :max="100" :precision="2" style="width: 100%" />
          </a-form-item>
          <a-form-item label="材料质量（0-100）">
            <a-input-number v-model:value="inputForm.materialScore" :min="0" :max="100" :precision="2" style="width: 100%" />
          </a-form-item>
          <a-form-item label="答辩表现（0-100）">
            <a-input-number v-model:value="inputForm.defenseScore" :min="0" :max="100" :precision="2" style="width: 100%" />
          </a-form-item>
        </div>
      </a-form>
    </a-modal>

    <a-modal v-model:open="reviewModalOpen" title="成绩复核" :confirm-loading="submitting" ok-text="提交复核" @ok="submitReview">
      <a-form layout="vertical">
        <a-form-item label="复核结果" required>
          <a-radio-group v-model:value="reviewForm.decision">
            <a-radio value="APPROVED">通过</a-radio>
            <a-radio value="RETURNED">退回</a-radio>
          </a-radio-group>
        </a-form-item>
        <a-form-item label="复核意见">
          <a-textarea v-model:value="reviewForm.comment" :rows="4" />
        </a-form-item>
      </a-form>
    </a-modal>
  </main>
</template>

<style scoped>
.page-alert {
  margin-bottom: 16px;
}
</style>