<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { materialsApi, SubmissionPayload } from '../../api/materials';

const route = useRoute();
const router = useRouter();
const submissionId = ref<number | null>(null);
const materialTypeId = ref(1);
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

function payload(): SubmissionPayload {
  return {
    batchId: 1,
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
    materialCode: 'INTERNSHIP_MANUAL',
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
  const idParam = route.params.id;
  if (idParam) {
    submissionId.value = Number(idParam);
    const [versions] = await Promise.all([
      materialsApi.versions(submissionId.value),
    ]);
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

.actions {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  margin-top: 16px;
}
</style>
