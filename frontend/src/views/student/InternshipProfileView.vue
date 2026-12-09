<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue';
import { internshipApi, InternshipItem, InternshipPayload } from '../../api/internships';
import { materialsApi, BatchItem } from '../../api/materials';

const records = ref<InternshipItem[]>([]);
const batches = ref<BatchItem[]>([]);
const loading = ref(false);
const saving = ref(false);
const editingId = ref<number | null>(null);
const message = ref('');
const messageType = ref<'success' | 'error'>('success');

const emptyForm = (): InternshipPayload => ({
  batchId: batches.value[0]?.id,
  internType: 'CENTRALIZED',
  unitName: '',
  unitCreditCode: '',
  unitAddress: '',
  position: '',
  enterpriseMentor: '',
  mentorPhone: '',
  startDate: '',
  endDate: '',
});
const form = reactive<InternshipPayload>(emptyForm());

function startCreate() {
  editingId.value = null;
  Object.assign(form, emptyForm());
}

function startEdit(record: InternshipItem) {
  editingId.value = record.id;
  Object.assign(form, {
    batchId: record.batchId,
    internType: record.internType,
    unitName: record.unitName,
    unitCreditCode: record.unitCreditCode,
    unitAddress: record.unitAddress,
    position: record.position,
    enterpriseMentor: record.enterpriseMentor,
    mentorPhone: record.mentorPhone,
    startDate: record.startDate,
    endDate: record.endDate,
  });
}

async function save() {
  saving.value = true;
  message.value = '';
  try {
    if (editingId.value) {
      await internshipApi.update(editingId.value, form);
    } else {
      await internshipApi.create(form);
    }
    messageType.value = 'success';
    message.value = '实习信息已保存';
    editingId.value = null;
    await load();
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '保存失败';
  } finally {
    saving.value = false;
  }
}

function typeLabel(value: string): string {
  return value === 'DISPERSED' ? '分散实习' : '集中实习';
}

async function load() {
  loading.value = true;
  try {
    const [page, batchPage] = await Promise.all([
      internshipApi.list(1, 50),
      materialsApi.listBatches(1, 50),
    ]);
    records.value = page.items;
    batches.value = batchPage.items;
    if (!records.value.length && !editingId.value) {
      startCreate();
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
        <h1 class="page-title">我的实习信息</h1>
        <p class="page-subtitle">维护实习类型、单位、岗位和起止时间</p>
      </div>
      <a-button type="primary" @click="startCreate">新增实习信息</a-button>
    </div>

    <a-alert v-if="message" :type="messageType" :message="message" show-icon class="page-alert" />

    <a-row :gutter="[16, 16]">
      <a-col :xs="24" :xl="14">
        <div class="content-card">
          <h2 class="section-title">实习档案</h2>
          <a-table
            :data-source="records"
            :loading="loading"
            row-key="id"
            :pagination="false"
            scroll-x="760"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.key === 'action'">
                <a-button type="link" size="small" @click="startEdit(record)">编辑</a-button>
              </template>
              <template v-else-if="column.dataIndex === 'internType'">
                {{ typeLabel(record.internType) }}
              </template>
            </template>
          </a-table>
          <a-empty v-if="!loading && !records.length" description="尚未填写实习信息" />
        </div>
      </a-col>

      <a-col :xs="24" :xl="10">
        <div class="content-card form-card">
          <h2 class="section-title">{{ editingId ? '编辑实习信息' : '填写实习信息' }}</h2>
          <a-form layout="vertical" @finish="save">
            <a-form-item label="实习批次" name="batchId">
              <a-select v-model:value="form.batchId" placeholder="请选择实习批次">
                <a-select-option v-for="batch in batches" :key="batch.id" :value="batch.id">
                  {{ batch.batchName }}
                </a-select-option>
              </a-select>
            </a-form-item>

            <a-form-item label="实习类型" name="internType">
              <a-radio-group v-model:value="form.internType">
                <a-radio value="CENTRALIZED">集中实习</a-radio>
                <a-radio value="DISPERSED">分散实习</a-radio>
              </a-radio-group>
            </a-form-item>

            <a-form-item label="实习单位" name="unitName">
              <a-input v-model:value="form.unitName" placeholder="请输入单位全称" />
            </a-form-item>

            <a-form-item v-if="form.internType === 'DISPERSED'" label="统一社会信用代码" name="unitCreditCode">
              <a-input v-model:value="form.unitCreditCode" placeholder="请输入18位统一社会信用代码" />
            </a-form-item>

            <a-form-item label="单位地址" name="unitAddress">
              <a-textarea v-model:value="form.unitAddress" :rows="2" placeholder="请输入单位详细地址" />
            </a-form-item>

            <a-form-item label="实习岗位" name="position">
              <a-input v-model:value="form.position" placeholder="请输入岗位名称" />
            </a-form-item>

            <a-form-item label="企业导师" name="enterpriseMentor">
              <a-input v-model:value="form.enterpriseMentor" placeholder="请输入企业导师姓名" />
            </a-form-item>

            <a-form-item label="导师联系方式" name="mentorPhone">
              <a-input v-model:value="form.mentorPhone" placeholder="请输入联系电话" />
            </a-form-item>

            <div class="date-row">
              <a-form-item label="开始日期" name="startDate">
                <a-date-picker v-model:value="form.startDate" style="width: 100%" />
              </a-form-item>
              <a-form-item label="结束日期" name="endDate">
                <a-date-picker v-model:value="form.endDate" style="width: 100%" />
              </a-form-item>
            </div>

            <div class="form-actions">
              <a-button v-if="editingId" @click="startCreate">取消编辑</a-button>
              <a-button type="primary" html-type="submit" :loading="saving">保存</a-button>
            </div>
          </a-form>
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

.form-card {
  position: sticky;
  top: 72px;
}

.date-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}

.form-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}
</style>
