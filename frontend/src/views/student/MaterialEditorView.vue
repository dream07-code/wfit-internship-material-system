<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import {
  BatchItem,
  MaterialTypeItem,
  materialsApi,
  SubmissionPayload,
} from '../../api/materials';

const route = useRoute();
const router = useRouter();
const submissionId = ref<number | null>(null);
const batchId = ref<number | null>(null);
const materialTypeId = ref<number | null>(null);
const batches = ref<BatchItem[]>([]);
const materialTypes = ref<MaterialTypeItem[]>([]);
const form = reactive({
  contentText: '',
});
const selectedFile = ref<File | null>(null);
const attachmentFileIds = ref<number[]>([]);
const loading = ref(false);
const message = ref('');

function parseContent(contentJson: string): string {
  try {
    const parsed = JSON.parse(contentJson || '{}');
    return typeof parsed.text === 'string' ? parsed.text : contentJson;
  } catch {
    return contentJson;
  }
}

function selectedMaterialCode(): string {
  return materialTypes.value.find(item => item.id === materialTypeId.value)?.materialCode
    ?? 'INTERNSHIP_MANUAL';
}

function payload(): SubmissionPayload {
  if (batchId.value == null || materialTypeId.value == null) {
    throw new Error('请选择实习批次和材料类型');
  }
  return {
    batchId: batchId.value,
    materialTypeId: materialTypeId.value,
    contentJson: JSON.stringify({ text: form.contentText }),
    attachmentFileIds: attachmentFileIds.value,
  };
}

async function saveDraft() {
  loading.value = true;
  message.value = '';
  try {
    if (!submissionId.value) {
      const created = await materialsApi.createSubmission(payload());
      submissionId.value = created.id;
    } else {
      await materialsApi.updateDraft(submissionId.value, payload());
    }
    message.value = '草稿已保存';
  } finally {
    loading.value = false;
  }
}

async function uploadIfNeeded() {
  if (!selectedFile.value) {
    return;
  }
  const uploaded = await materialsApi.uploadFile(selectedFile.value, {
    materialCode: selectedMaterialCode(),
  });
  attachmentFileIds.value = [uploaded.fileId];
  selectedFile.value = null;
}

async function submit() {
  loading.value = true;
  message.value = '';
  try {
    await uploadIfNeeded();
    if (!submissionId.value) {
      const created = await materialsApi.createSubmission(payload());
      submissionId.value = created.id;
    } else {
      await materialsApi.updateDraft(submissionId.value, payload());
    }
    await materialsApi.submit(submissionId.value, payload());
    message.value = '已提交审核';
    await router.push('/student/materials');
  } finally {
    loading.value = false;
  }
}

onMounted(async () => {
  const [batchPage, materialPage] = await Promise.all([
    materialsApi.listBatches(1, 50),
    materialsApi.listMaterialTypes(1, 50),
  ]);
  batches.value = batchPage.items;
  materialTypes.value = materialPage.items;
  batchId.value = batchPage.items[0]?.id ?? null;
  materialTypeId.value = materialPage.items[0]?.id ?? null;

  const idParam = route.params.id;
  if (idParam) {
    submissionId.value = Number(idParam);
    const [submissions, versions] = await Promise.all([
      materialsApi.listSubmissions(1, 100),
      materialsApi.versions(submissionId.value),
    ]);
    const detail = submissions.items.find(item => item.id === submissionId.value);
    if (detail) {
      batchId.value = detail.batchId;
      materialTypeId.value = detail.materialTypeId;
    }
    if (versions.length) {
      form.contentText = parseContent(versions[versions.length - 1].contentJson);
    }
  }
});
</script>

<template>
  <main class="page">
    <div class="page-header">
      <h1>材料编辑</h1>
      <el-button @click="router.back()">返回</el-button>
    </div>

    <el-form label-position="top" class="editor-form">
      <div class="selection-row">
        <el-form-item label="实习批次">
          <el-select v-model="batchId" class="selection-field">
            <el-option
              v-for="batch in batches"
              :key="batch.id"
              :label="batch.batchName"
              :value="batch.id"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="材料类型">
          <el-select v-model="materialTypeId" class="selection-field">
            <el-option
              v-for="material in materialTypes"
              :key="material.id"
              :label="material.materialName"
              :value="material.id"
            />
          </el-select>
        </el-form-item>
      </div>

      <el-form-item label="材料内容">
        <el-input
          v-model="form.contentText"
          type="textarea"
          :rows="12"
          placeholder="请输入实习材料正文"
        />
      </el-form-item>

      <el-form-item label="附件">
        <input
          type="file"
          accept=".pdf,.doc,.docx,.jpg,.jpeg,.png"
          aria-label="附件"
          @change="event => selectedFile = (event.target as HTMLInputElement).files?.[0] ?? null"
        />
      </el-form-item>

      <el-alert v-if="message" type="success" :title="message" :closable="false" />

      <div class="actions">
        <el-button :loading="loading" @click="saveDraft">保存草稿</el-button>
        <el-button type="primary" :loading="loading" @click="submit">提交审核</el-button>
      </div>
    </el-form>
  </main>
</template>

<style scoped>
.page {
  padding: 24px;
  max-width: 900px;
  margin: 0 auto;
}

.page-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20px;
}

.page-header h1 {
  margin: 0;
  font-size: 22px;
}

.editor-form {
  background: #fff;
  padding: 24px;
  border-radius: 8px;
}

.selection-row {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(240px, 1fr));
  gap: 16px;
}

.selection-field {
  width: 100%;
}

.actions {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  margin-top: 16px;
}
</style>
