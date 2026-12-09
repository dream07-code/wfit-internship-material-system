<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import {
  adminApi,
  buildReportSummary,
  MaterialTypeItem,
  MaterialTypePayload,
} from '../../api/admin';

const materialTypes = ref<MaterialTypeItem[]>([]);
const report = ref(buildReportSummary(0, 0, 0, []));
const total = ref(0);
const page = ref(1);
const pageSize = ref(50);
const loading = ref(false);
const modalOpen = ref(false);
const editing = ref<MaterialTypeItem | null>(null);
const submitting = ref(false);
const message = ref('');
const messageType = ref<'success' | 'error'>('success');

const form = reactive({
  materialCode: '',
  materialName: '',
  description: '',
  applicableInternTypes: 'ALL',
  submitterRole: 'STUDENT',
  required: true,
  requireCollegeReview: true,
  requirePaperCheck: true,
  allowedExtensions: '.pdf,.doc,.docx,.jpg,.png',
  maxFileSize: 20971520,
  maxFileCount: 5,
  formSchema: '{"fields":[]}',
  validationRules: '{}',
  templatePath: '',
  deadlineAt: '',
  sortOrder: 10,
  status: 'ACTIVE',
});

const statusRows = computed(() => Object.entries(report.value.statusCounts));

async function load() {
  loading.value = true;
  try {
    const [typePage, submissions] = await Promise.all([
      adminApi.listMaterialTypes(page.value, pageSize.value),
      adminApi.listAllSubmissions(),
    ]);
    materialTypes.value = typePage.items;
    total.value = typePage.total;
    report.value = buildReportSummary(0, 0, typePage.total, submissions.items);
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '加载材料配置失败';
  } finally {
    loading.value = false;
  }
}

function openModal(item?: MaterialTypeItem) {
  editing.value = item ?? null;
  form.materialCode = item?.materialCode ?? '';
  form.materialName = item?.materialName ?? '';
  form.description = item?.description ?? '';
  form.applicableInternTypes = item?.applicableInternTypes ?? 'ALL';
  form.submitterRole = item?.submitterRole ?? 'STUDENT';
  form.required = item?.required ?? true;
  form.requireCollegeReview = item?.requireCollegeReview ?? true;
  form.requirePaperCheck = item?.requirePaperCheck ?? true;
  form.allowedExtensions = item?.allowedExtensions ?? '.pdf,.doc,.docx,.jpg,.png';
  form.maxFileSize = item?.maxFileSize ?? 20971520;
  form.maxFileCount = item?.maxFileCount ?? 5;
  form.formSchema = item?.formSchema ?? '{"fields":[]}';
  form.validationRules = item?.validationRules ?? '{}';
  form.templatePath = item?.templatePath ?? '';
  form.deadlineAt = item?.deadlineAt?.slice(0, 16) ?? '';
  form.sortOrder = item?.sortOrder ?? 10;
  form.status = item?.status ?? 'ACTIVE';
  modalOpen.value = true;
}

async function save() {
  submitting.value = true;
  try {
    const payload: MaterialTypePayload = {
      materialCode: form.materialCode.trim(),
      materialName: form.materialName.trim(),
      description: form.description.trim() || null,
      applicableInternTypes: form.applicableInternTypes,
      submitterRole: form.submitterRole,
      required: form.required,
      requireCollegeReview: form.requireCollegeReview,
      requirePaperCheck: form.requirePaperCheck,
      allowedExtensions: form.allowedExtensions.trim() || null,
      maxFileSize: Number(form.maxFileSize),
      maxFileCount: Number(form.maxFileCount),
      formSchema: form.formSchema || '{"fields":[]}',
      validationRules: form.validationRules || '{}',
      templatePath: form.templatePath.trim() || null,
      deadlineAt: form.deadlineAt ? `${form.deadlineAt}:00` : null,
      sortOrder: Number(form.sortOrder),
      status: form.status,
    };
    if (editing.value) {
      await adminApi.updateMaterialType(editing.value.id, payload);
    } else {
      await adminApi.createMaterialType(payload);
    }
    modalOpen.value = false;
    messageType.value = 'success';
    message.value = editing.value ? '材料配置已更新' : '材料配置已创建';
    await load();
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '保存材料配置失败';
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
        <h1 class="page-title">材料与审核</h1>
        <p class="page-subtitle">维护 7 类材料规则，查看提交状态和审核概览。</p>
      </div>
      <a-button type="primary" @click="openModal()">新建材料类型</a-button>
    </div>

    <a-alert v-if="message" :type="messageType" :message="message" show-icon class="page-alert" />

    <div class="content-card">
      <div class="summary-row">
        <div class="summary-item"><strong>{{ report.submissions }}</strong><span>提交总数</span></div>
        <div class="summary-item"><strong>{{ report.pending }}</strong><span>待审核</span></div>
        <div class="summary-item"><strong>{{ report.returned }}</strong><span>已退回</span></div>
        <div class="summary-item"><strong>{{ report.archived }}</strong><span>已归档</span></div>
      </div>

      <h2 class="section-title">材料配置</h2>
      <a-table
        :columns="[
          { title: '编码', dataIndex: 'materialCode', width: 180 },
          { title: '名称', dataIndex: 'materialName', width: 150 },
          { title: '提交人', dataIndex: 'submitterRole', width: 100 },
          { title: '必须', dataIndex: 'required', width: 80 },
          { title: '学院复核', dataIndex: 'requireCollegeReview', width: 100 },
          { title: '纸质核对', dataIndex: 'requirePaperCheck', width: 100 },
          { title: '状态', dataIndex: 'status', width: 90 },
          { title: '操作', key: 'action', width: 90 },
        ]"
        :data-source="materialTypes"
        :loading="loading"
        row-key="id"
        :pagination="false"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'action'">
            <a-button type="link" size="small" @click="openModal(record)">编辑</a-button>
          </template>
          <template v-else-if="column.dataIndex === 'required'">
            <a-tag :color="record.required ? 'green' : 'default'">{{ record.required ? '是' : '否' }}</a-tag>
          </template>
          <template v-else-if="column.dataIndex === 'requireCollegeReview'">
            <a-tag :color="record.requireCollegeReview ? 'blue' : 'default'">{{ record.requireCollegeReview ? '是' : '否' }}</a-tag>
          </template>
          <template v-else-if="column.dataIndex === 'requirePaperCheck'">
            <a-tag :color="record.requirePaperCheck ? 'gold' : 'default'">{{ record.requirePaperCheck ? '是' : '否' }}</a-tag>
          </template>
        </template>
      </a-table>
      <div class="pagination-row">
        <a-pagination v-model:current="page" v-model:pageSize="pageSize" :total="total" show-size-changer @change="load" />
      </div>
    </div>

    <div class="content-card">
      <h2 class="section-title">状态分布</h2>
      <div class="status-bars">
        <div v-for="[status, count] in statusRows" :key="status" class="status-bar-row">
          <span>{{ status }}</span>
          <div class="status-bar-track"><div class="status-bar-fill" :style="{ width: `${Math.min(100, count * 10)}%` }"></div></div>
          <strong>{{ count }}</strong>
        </div>
        <a-empty v-if="!statusRows.length" description="暂无提交记录" />
      </div>
    </div>

    <a-modal v-model:open="modalOpen" :title="editing ? '编辑材料类型' : '新建材料类型'" :confirm-loading="submitting" @ok="save">
      <a-form layout="vertical">
        <div class="form-grid">
          <a-form-item label="材料编码" required>
            <a-input v-model:value="form.materialCode" :disabled="Boolean(editing)" />
          </a-form-item>
          <a-form-item label="材料名称" required>
            <a-input v-model:value="form.materialName" />
          </a-form-item>
          <a-form-item label="适用实习类型">
            <a-select v-model:value="form.applicableInternTypes">
              <a-select-option value="ALL">全部</a-select-option>
              <a-select-option value="CENTRALIZED">集中实习</a-select-option>
              <a-select-option value="DISPERSED">分散实习</a-select-option>
            </a-select>
          </a-form-item>
          <a-form-item label="提交角色">
            <a-select v-model:value="form.submitterRole">
              <a-select-option value="STUDENT">学生</a-select-option>
              <a-select-option value="TEACHER">教师</a-select-option>
            </a-select>
          </a-form-item>
          <a-form-item label="排序">
            <a-input-number v-model:value="form.sortOrder" :min="0" :max="999" />
          </a-form-item>
          <a-form-item label="文件大小上限（字节）">
            <a-input-number v-model:value="form.maxFileSize" :min="1024" />
          </a-form-item>
          <a-form-item label="文件数量上限">
            <a-input-number v-model:value="form.maxFileCount" :min="0" :max="20" />
          </a-form-item>
          <a-form-item label="状态">
            <a-select v-model:value="form.status">
              <a-select-option value="ACTIVE">启用</a-select-option>
              <a-select-option value="DISABLED">停用</a-select-option>
            </a-select>
          </a-form-item>
        </div>
        <a-form-item label="描述">
          <a-textarea v-model:value="form.description" :rows="3" />
        </a-form-item>
        <a-form-item label="允许扩展名">
          <a-input v-model:value="form.allowedExtensions" />
        </a-form-item>
        <a-form-item label="材料规则">
          <div class="switch-row">
            <a-checkbox v-model:checked="form.required">必填</a-checkbox>
            <a-checkbox v-model:checked="form.requireCollegeReview">学院复核</a-checkbox>
            <a-checkbox v-model:checked="form.requirePaperCheck">纸质核对</a-checkbox>
          </div>
        </a-form-item>
        <a-form-item label="表单 Schema">
          <a-textarea v-model:value="form.formSchema" :rows="4" />
        </a-form-item>
        <a-form-item label="校验规则 JSON">
          <a-textarea v-model:value="form.validationRules" :rows="3" />
        </a-form-item>
      </a-form>
    </a-modal>
  </main>
</template>

<style scoped>
.page-alert {
  margin-bottom: 16px;
}

.summary-row {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 18px;
}

.summary-item {
  padding: 14px;
  border: 1px solid var(--ant-border);
  border-radius: 10px;
  background: #fafafa;
}

.summary-item strong {
  display: block;
  color: #1E3A5F;
  font-size: 24px;
}

.summary-item span {
  color: #8c8c8c;
  font-size: 12px;
}

.status-bars {
  display: grid;
  gap: 10px;
}

.status-bar-row {
  display: grid;
  grid-template-columns: 180px 1fr 50px;
  align-items: center;
  gap: 12px;
  font-size: 12px;
}

.status-bar-track {
  height: 10px;
  overflow: hidden;
  border-radius: 999px;
  background: #f0f0f0;
}

.status-bar-fill {
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, #1E3A5F, #4A90E2);
}

.switch-row {
  display: flex;
  gap: 18px;
  flex-wrap: wrap;
}

.pagination-row {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}

@media (max-width: 700px) {
  .summary-row {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .status-bar-row {
    grid-template-columns: 100px 1fr 40px;
  }
}
</style>