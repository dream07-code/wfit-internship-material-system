<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import { patrolApi, PatrolItem } from '../../api/patrols';
import { materialsApi, BatchItem } from '../../api/materials';
import { internshipApi, InternshipItem } from '../../api/internships';

const batches = ref<BatchItem[]>([]);
const students = ref<InternshipItem[]>([]);
const records = ref<PatrolItem[]>([]);
const loading = ref(false);
const saving = ref(false);
const selectedFile = ref<File | null>(null);
const message = ref('');
const messageType = ref<'success' | 'error'>('success');

const form = reactive({
  batchId: 0,
  studentId: undefined as number | undefined,
  patrolAt: '',
  patrolMethod: 'ONSITE',
  patrolPlace: '',
  studentPerformance: '',
});

const methodLabel = computed(() => ({
  ONSITE: '实地巡视',
  ONLINE: '线上巡视',
  PHONE: '电话巡视',
}));

async function submit() {
  saving.value = true;
  message.value = '';
  try {
    let photoFileId: number | undefined;
    if (selectedFile.value) {
      const uploaded = await materialsApi.uploadFile(selectedFile.value, { materialCode: 'PATROL_FORM' });
      photoFileId = uploaded.fileId;
      selectedFile.value = null;
    }
    await patrolApi.create({
      batchId: form.batchId,
      studentId: form.studentId,
      patrolAt: form.patrolAt,
      patrolMethod: form.patrolMethod,
      patrolPlace: form.patrolPlace,
      studentPerformance: form.studentPerformance,
      photoFileId,
    });
    messageType.value = 'success';
    message.value = '巡视记录已提交';
    form.studentId = undefined;
    form.patrolPlace = '';
    form.studentPerformance = '';
    await load();
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '提交失败';
  } finally {
    saving.value = false;
  }
}

function formatDateTime(value: string): string {
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : date.toLocaleString('zh-CN', { hour12: false });
}

async function load() {
  loading.value = true;
  try {
    const [batchPage, studentPage, patrolPage] = await Promise.all([
      materialsApi.listBatches(1, 50),
      internshipApi.list(1, 100),
      patrolApi.list(1, 50),
    ]);
    batches.value = batchPage.items;
    students.value = studentPage.items;
    records.value = patrolPage.items;
    if (!form.batchId && batches.value.length) {
      form.batchId = batches.value[0].id;
    }
    if (!form.patrolAt) {
      const now = new Date();
      now.setMinutes(now.getMinutes() - now.getTimezoneOffset());
      form.patrolAt = now.toISOString().slice(0, 16);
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
        <h1 class="page-title">巡视情况表</h1>
        <p class="page-subtitle">记录巡视时间、地点、方式、学生表现及现场照片</p>
      </div>
      <a-button :loading="loading" @click="load">刷新</a-button>
    </div>

    <a-alert v-if="message" :type="messageType" :message="message" show-icon class="page-alert" />

    <a-row :gutter="[16, 16]">
      <a-col :xs="24" :xl="10">
        <div class="content-card">
          <h2 class="section-title">填写巡视记录</h2>
          <a-form layout="vertical" @finish="submit">
            <a-form-item label="实习批次" name="batchId">
              <a-select v-model:value="form.batchId" placeholder="请选择实习批次">
                <a-select-option v-for="batch in batches" :key="batch.id" :value="batch.id">{{ batch.batchName }}</a-select-option>
              </a-select>
            </a-form-item>

            <a-form-item label="巡视学生" name="studentId">
              <a-select v-model:value="form.studentId" allow-clear placeholder="可选择具体学生">
                <a-select-option v-for="student in students" :key="student.id" :value="student.studentId">
                  {{ student.studentName }}（{{ student.studentNo }}）
                </a-select-option>
              </a-select>
            </a-form-item>

            <a-form-item label="巡视时间" name="patrolAt">
              <a-input v-model:value="form.patrolAt" type="datetime-local" />
            </a-form-item>

            <a-form-item label="巡视方式" name="patrolMethod">
              <a-radio-group v-model:value="form.patrolMethod">
                <a-radio value="ONSITE">实地</a-radio>
                <a-radio value="ONLINE">线上</a-radio>
                <a-radio value="PHONE">电话</a-radio>
              </a-radio-group>
            </a-form-item>

            <a-form-item label="巡视地点" name="patrolPlace">
              <a-input v-model:value="form.patrolPlace" placeholder="请输入巡视地点" />
            </a-form-item>

            <a-form-item label="学生表现与情况记录" name="studentPerformance">
              <a-textarea v-model:value="form.studentPerformance" :rows="8" placeholder="填写学生出勤、工作表现和存在问题" />
            </a-form-item>

            <a-form-item label="现场照片或扫描件" name="photo">
              <input type="file" accept=".pdf,.doc,.docx,.jpg,.jpeg,.png" @change="event => selectedFile = (event.target as HTMLInputElement).files?.[0] ?? null" />
              <div class="page-subtitle">支持 PDF、Word、JPG、PNG</div>
            </a-form-item>

            <a-button type="primary" html-type="submit" :loading="saving" block>提交巡视记录</a-button>
          </a-form>
        </div>
      </a-col>

      <a-col :xs="24" :xl="14">
        <div class="content-card">
          <h2 class="section-title">巡视记录</h2>
          <a-table :data-source="records" :loading="loading" row-key="id" :pagination="false" scroll-x="760">
            <template #bodyCell="{ column, record }">
              <template v-if="column.dataIndex === 'patrolAt'">{{ formatDateTime(record.patrolAt) }}</template>
              <template v-else-if="column.dataIndex === 'patrolMethod'">{{ methodLabel[record.patrolMethod] ?? record.patrolMethod }}</template>
              <template v-else-if="column.dataIndex === 'studentName'">{{ record.studentName || '全体学生' }}</template>
            </template>
          </a-table>
          <a-empty v-if="!loading && !records.length" description="暂无巡视记录" />
        </div>
      </a-col>
    </a-row>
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
