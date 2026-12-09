<script setup lang="ts">
import { computed } from 'vue';
import { useRoute } from 'vue-router';
import OrganizationView from './OrganizationView.vue';
import BatchManagementView from './BatchManagementView.vue';
import MaterialManagementView from './MaterialManagementView.vue';
import ReportsArchiveView from './ReportsArchiveView.vue';

const route = useRoute();

const componentMap: Record<string, unknown> = {
  organization: OrganizationView,
  batches: BatchManagementView,
  materials: MaterialManagementView,
  reports: ReportsArchiveView,
};

const activeComponent = computed(() => componentMap[String(route.params.module ?? '')] ?? OrganizationView);
</script>

<template>
  <component :is="activeComponent" />
</template>