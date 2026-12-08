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
const messageType = ref<'success' | 'error'>('success');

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
    messageType.value = 'success';
    message.value = '草稿已保存';
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '保存失败';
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
    messageType.value = 'success';
    message.value = '已提交审核';
    await router.push('/student/materials');
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '提交失败';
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
  <main class="page-container">
    <div class="toolbar">
      <div>
        <h1 class="page-title">材料编辑</h1>
        <p class="page-subtitle">选择批次和材料类型，填写正文并上传附件</p>
      </div>
      <a-button @click="router.back()">返回</a-button>
    </div>

    <div class="content-card editor-card">
      <a-alert
        v-if="message"
        :type="messageType"
        :message="message"
        show-icon
        class="editor-alert"
      />

      <a-form layout="vertical" @finish="submit">
        <div class="form-grid">
          <a-form-item label="实习批次" name="batchId">
            <a-select
              v-model:value="batchId"
              placeholder="请选择实习批次"
              size="large"
            >
              <a-select-option
                v-for="batch in batches"
                :key="batch.id"
                :value="batch.id"
              >
                {{ batch.batchName }}
              </a-select-option>
            </a-select>
          </a-form-item>

          <a-form-item label="材料类型" name="materialTypeId">
            <a-select
              v-model:value="materialTypeId"
              placeholder="请选择材料类型"
              size="large"
            >
              <a-select-option
                v-for="material in materialTypes"
                :key="material.id"
                :value="material.id"
              >
                {{ material.materialName }}
              </a-select-option>
            </a-select>
          </a-form-item>
        </div>

        <a-form-item label="材料内容" name="content">
          <a-textarea
            aria-label="材料内容"
            v-model:value="form.contentText"
            :rows="14"
            placeholder="请输入实习材料正文"
          />
        </a-form-item>

        <a-form-item label="附件" name="file">
          <div class="file-row">
            <input
              type="file"
              accept=".pdf,.doc,.docx,.jpg,.jpeg,.png"
              aria-label="附件"
              @change="event => selectedFile = (event.target as HTMLInputElement).files?.[0] ?? null"
            />
            <span class="page-subtitle">支持 PDF、Word、JPG、PNG，单个文件不超过限制</span>
          </div>
        </a-form-item>

        <div class="editor-actions">
          <a-button :loading="loading" @click="saveDraft">保存草稿</a-button>
          <a-button type="primary" html-type="button" :loading="loading" @click="submit">
            提交审核
          </a-button>
        </div>
      </a-form>
    </div>
  </main>
</template>

<style scoped>
.editor-card {
  max-width: 980px;
}

.editor-alert {
  margin-bottom: 18px;
}

.file-row {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.editor-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 8px;
}
</style>
