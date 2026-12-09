<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import { dispersedApi, DispersedApplicationItem, DispersedApplicationPayload } from '../../api/dispersed';
import { materialsApi, BatchItem } from '../../api/materials';
import { useAuthStore } from '../../stores/auth';

const auth = useAuthStore();
const items = ref<DispersedApplicationItem[]>([]);
const batches = ref<BatchItem[]>([]);
const loading = ref(false);
const saving = ref(false);
const selectedFile = ref<File | null>(null);
const message = ref('');
const messageType = ref<'success' | 'error'>('success');
const reviewModal = reactive({ open: false, id: 0, stage: 'teacher' as 'teacher' | 'college', decision: 'APPROVED' as 'APPROVED' | 'REJECTED', comment: '' });

const emptyForm = (): DispersedApplicationPayload => ({
  batchId: batches.value[0]?.id ?? 0,
  unitName: '',
  unitCreditCode: '',
  unitAddress: '',
  position: '',
  enterpriseMentor: '',
  mentorPhone: '',
  parentConsentFileId: 0,
});
const form = reactive<DispersedApplicationPayload>(emptyForm());

const isStudent = computed(() => auth.user?.primaryRole === 'STUDENT');
const isTeacher = computed(() => auth.user?.primaryRole === 'TEACHER');
const isReviewer = computed(() => ['COLLEGE_ADMIN', 'SCHOOL_ADMIN'].includes(auth.user?.primaryRole ?? ''));

function statusLabel(value: string): string {
  const map: Record<string, string> = {
    PENDING: '待处理', APPROVED: '已通过', REJECTED: '已退回',
    NOT_RECEIVED: '未领取', PENDING_RECEIPT: '待领取', RECEIVED: '已领取',
  };
  return map[value] ?? value;
}

async function uploadConsent() {
  if (!selectedFile.value) {
    throw new Error('请先上传家长知情同意书');
  }
  const uploaded = await materialsApi.uploadFile(selectedFile.value, { materialCode: 'DISPERSED_APPLICATION' });
  form.parentConsentFileId = uploaded.fileId;
  selectedFile.value = null;
}

async function submitApplication() {
  saving.value = true;
  message.value = '';
  try {
    await uploadConsent();
    await dispersedApi.create(form);
    messageType.value = 'success';
    message.value = '分散实习申请已提交';
    Object.assign(form, emptyForm());
    await load();
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '提交失败';
  } finally {
    saving.value = false;
  }
}

function openReview(item: DispersedApplicationItem, stage: 'teacher' | 'college') {
  reviewModal.id = item.id;
  reviewModal.stage = stage;
  reviewModal.decision = 'APPROVED';
  reviewModal.comment = '';
  reviewModal.open = true;
}

async function submitReview() {
  saving.value = true;
  try {
    await dispersedApi.review(reviewModal.id, reviewModal.stage, reviewModal.decision, reviewModal.comment);
    reviewModal.open = false;
    messageType.value = 'success';
    message.value = '审核已完成';
    await load();
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '审核失败';
  } finally {
    saving.value = false;
  }
}

async function requestLetter(item: DispersedApplicationItem, mode: 'ELECTRONIC' | 'PAPER') {
  try {
    await dispersedApi.requestLetter(item.id, mode);
    messageType.value = 'success';
    message.value = mode === 'ELECTRONIC' ? '电子介绍信已生成' : '纸质领取申请已提交';
    await load();
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '申请失败';
  }
}

async function markReceived(item: DispersedApplicationItem) {
  if (!item.letterId) return;
  try {
    await dispersedApi.markLetterReceived(item.letterId);
    messageType.value = 'success';
    message.value = '已确认领取';
    await load();
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '操作失败';
  }
}

async function load() {
  loading.value = true;
  try {
    const [page, batchPage] = await Promise.all([
      dispersedApi.list(1, 100),
      materialsApi.listBatches(1, 50),
    ]);
    items.value = page.items;
    batches.value = batchPage.items;
    if (!form.batchId && batches.value.length) {
      form.batchId = batches.value[0].id;
    }
  } finally {
    loading.value = false;
  }
}

onMounted(load);
</script>

<template>
  <main class="page-container">
    <div class="toolbar">
      <div>
        <h1 class="page-title">分散实习申请与介绍信</h1>
        <p class="page-subtitle">学生提交申请，指导教师和学院分级审核，通过后申请介绍信。</p>
      </div>
      <a-button :loading="loading" @click="load">刷新</a-button>
    </div>

    <a-alert v-if="message" :type="messageType" :message="message" show-icon class="page-alert" />

    <a-row :gutter="[16, 16]">
      <a-col v-if="isStudent" :xs="24" :xl="9">
        <div class="content-card">
          <h2 class="section-title">提交申请</h2>
          <a-form layout="vertical" @finish="submitApplication">
            <a-form-item label="实习批次" name="batchId">
              <a-select v-model:value="form.batchId" placeholder="请选择批次">
                <a-select-option v-for="batch in batches" :key="batch.id" :value="batch.id">{{ batch.batchName }}</a-select-option>
              </a-select>
            </a-form-item>
            <a-form-item label="实习单位" name="unitName"><a-input v-model:value="form.unitName" placeholder="单位全称" /></a-form-item>
            <a-form-item label="统一社会信用代码" name="unitCreditCode"><a-input v-model:value="form.unitCreditCode" placeholder="18位信用代码" /></a-form-item>
            <a-form-item label="单位地址" name="unitAddress"><a-textarea v-model:value="form.unitAddress" :rows="2" placeholder="详细地址" /></a-form-item>
            <a-form-item label="实习岗位" name="position"><a-input v-model:value="form.position" placeholder="岗位名称" /></a-form-item>
            <a-form-item label="企业导师" name="enterpriseMentor"><a-input v-model:value="form.enterpriseMentor" placeholder="导师姓名" /></a-form-item>
            <a-form-item label="导师电话" name="mentorPhone"><a-input v-model:value="form.mentorPhone" placeholder="联系电话" /></a-form-item>
            <a-form-item label="家长知情同意书" name="parentConsentFileId">
              <input type="file" accept=".pdf,.doc,.docx,.jpg,.jpeg,.png" @change="event => selectedFile = (event.target as HTMLInputElement).files?.[0] ?? null" />
              <div class="page-subtitle">支持 PDF、Word、JPG、PNG</div>
            </a-form-item>
            <a-button type="primary" html-type="submit" :loading="saving" block>提交申请</a-button>
          </a-form>
        </div>
      </a-col>

      <a-col :xs="24" :xl="isStudent ? 15 : 24">
        <div class="content-card">
          <h2 class="section-title">申请列表</h2>
          <a-table :data-source="items" :loading="loading" row-key="id" :pagination="false" scroll-x="980">
            <template #bodyCell="{ column, record }">
              <template v-if="column.key === 'status'">
                <a-space wrap>
                  <a-tag :color="record.teacherStatus === 'APPROVED' ? 'green' : record.teacherStatus === 'REJECTED' ? 'red' : 'blue'">教师：{{ statusLabel(record.teacherStatus) }}</a-tag>
                  <a-tag :color="record.collegeStatus === 'APPROVED' ? 'green' : record.collegeStatus === 'REJECTED' ? 'red' : 'blue'">学院：{{ statusLabel(record.collegeStatus) }}</a-tag>
                  <a-tag :color="record.finalStatus === 'APPROVED' ? 'green' : record.finalStatus === 'REJECTED' ? 'red' : 'blue'">最终：{{ statusLabel(record.finalStatus) }}</a-tag>
                </a-space>
              </template>
              <template v-else-if="column.key === 'letter'">
                <template v-if="record.letterNo">
                  <div>{{ record.letterNo }}</div>
                  <div class="page-subtitle">{{ statusLabel(record.receiveStatus ?? '') }}</div>
                </template>
                <span v-else class="page-subtitle">未申请</span>
              </template>
              <template v-else-if="column.key === 'action'">
                <a-space wrap>
                  <a-button v-if="isTeacher && record.teacherStatus === 'PENDING'" size="small" type="link" @click="openReview(record, 'teacher')">教师审核</a-button>
                  <a-button v-if="isReviewer && record.teacherStatus === 'APPROVED' && record.collegeStatus === 'PENDING'" size="small" type="link" @click="openReview(record, 'college')">学院审核</a-button>
                  <template v-if="isStudent && record.finalStatus === 'APPROVED' && !record.letterId">
                    <a-button size="small" type="link" @click="requestLetter(record, 'ELECTRONIC')">电子介绍信</a-button>
                    <a-button size="small" type="link" @click="requestLetter(record, 'PAPER')">纸质领取</a-button>
                  </template>
                  <a-button v-if="isReviewer && record.letterId && record.receiveStatus !== 'RECEIVED'" size="small" type="link" @click="markReceived(record)">确认领取</a-button>
                </a-space>
              </template>
            </template>
          </a-table>
          <a-empty v-if="!loading && !items.length" description="暂无分散实习申请" />
        </div>
      </a-col>
    </a-row>

    <a-modal v-model:open="reviewModal.open" title="分散实习申请审核" :confirm-loading="saving" @ok="submitReview">
      <a-form layout="vertical">
        <a-form-item label="审核结果">
          <a-radio-group v-model:value="reviewModal.decision">
            <a-radio value="APPROVED">通过</a-radio>
            <a-radio value="REJECTED">退回</a-radio>
          </a-radio-group>
        </a-form-item>
        <a-form-item label="审核意见">
          <a-textarea v-model:value="reviewModal.comment" :rows="4" placeholder="填写审核意见（退回时必填）" />
        </a-form-item>
      </a-form>
    </a-modal>
  </main>
</template>

<style scoped>
.page-alert {
  margin-bottom: 16px;
}

.section-title {
  margin: 0 0 16px;
  font-size: 16px;
  font-weight: 650;
}
</style>
