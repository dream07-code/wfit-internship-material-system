<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import { useRouter } from 'vue-router';
import { BatchItem, MaterialTypeItem, materialsApi, SubmissionPayload } from '../../api/materials';

const router = useRouter();
const batches = ref<BatchItem[]>([]);
const materialTypes = ref<MaterialTypeItem[]>([]);
const batchId = ref<number | null>(null);
const materialTypeId = ref<number | null>(null);
const form = reactive({ note: '' });
const selectedFile = ref<File | null>(null);
const loading = ref(false);
const message = ref('');
const messageType = ref<'success' | 'error'>('success');

const teacherMaterialTypes = computed(() =>
  materialTypes.value.filter(item => item.submitterRole === 'TEACHER'),
);

function payload(): SubmissionPayload {
  if (batchId.value == null || materialTypeId.value == null) {
    throw new Error('请选择实习批次和巡视材料');
  }
  return {
    batchId: batchId.value,
    materialTypeId: materialTypeId.value,
    contentJson: JSON.stringify({ note: form.note }),
    attachmentFileIds: [],
  };
}

async function submit() {
  loading.value = true;
  message.value = '';
  try {
    const created = await materialsApi.createSubmission(payload());
    if (selectedFile.value) {
      const material = teacherMaterialTypes.value.find(item => item.id === materialTypeId.value);
      const uploaded = await materialsApi.uploadFile(selectedFile.value, {
        materialCode: material?.materialCode ?? 'PATROL_FORM',
      });
      const withFile: SubmissionPayload = {
        ...payload(),
        attachmentFileIds: [uploaded.fileId],
      };
      await materialsApi.updateDraft(created.id, withFile);
      await materialsApi.submit(created.id, withFile);
    } else {
      await materialsApi.submit(created.id, payload());
    }
    messageType.value = 'success';
    message.value = '巡视记录已提交';
    await router.push('/teacher/audits');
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
  materialTypeId.value = teacherMaterialTypes.value[0]?.id ?? null;
});
</script>

<template>
  <main class="page-container">
    <div class="toolbar">
      <div>
        <h1 class="page-title">填写巡视情况表</h1>
        <p class="page-subtitle">记录巡视时间、地点、方式和学生表现</p>
      </div>
      <a-button @click="router.back()">返回</a-button>
    </div>

    <div class="content-card patrol-card">
      <a-alert
        v-if="message"
        :type="messageType"
        :message="message"
        show-icon
        class="patrol-alert"
      />

      <a-form layout="vertical" @finish="submit">
        <div class="form-grid">
          <a-form-item label="实习批次" name="batchId">
            <a-select v-model:value="batchId" size="large" placeholder="请选择实习批次">
              <a-select-option
                v-for="batch in batches"
                :key="batch.id"
                :value="batch.id"
              >
                {{ batch.batchName }}
              </a-select-option>
            </a-select>
          </a-form-item>

          <a-form-item label="巡视材料" name="materialTypeId">
            <a-select v-model:value="materialTypeId" size="large" placeholder="请选择巡视材料">
              <a-select-option
                v-for="material in teacherMaterialTypes"
                :key="material.id"
                :value="material.id"
              >
                {{ material.materialName }}
              </a-select-option>
            </a-select>
          </a-form-item>
        </div>

        <a-form-item label="巡视记录" name="note">
          <a-textarea
            aria-label="巡视记录"
            v-model:value="form.note"
            :rows="12"
            placeholder="填写巡视时间、地点、方式和学生表现"
          />
        </a-form-item>

        <a-form-item label="现场照片或扫描件" name="file">
          <div class="file-row">
            <input
              type="file"
              accept=".pdf,.doc,.docx,.jpg,.jpeg,.png"
              aria-label="巡视附件"
              @change="event => selectedFile = (event.target as HTMLInputElement).files?.[0] ?? null"
            />
            <span class="page-subtitle">支持 PDF、Word、JPG、PNG</span>
          </div>
        </a-form-item>

        <div class="patrol-actions">
          <a-button type="primary" html-type="button" :loading="loading" @click="submit">
            提交巡视记录
          </a-button>
        </div>
      </a-form>
    </div>
  </main>
</template>

<style scoped>
.patrol-card {
  max-width: 980px;
}

.patrol-alert {
  margin-bottom: 18px;
}

.file-row {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.patrol-actions {
  display: flex;
  justify-content: flex-end;
}
</style>
