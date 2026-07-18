<script setup>
// Root app shell. Just renders the current route.
// Layout chrome (header / footer / nav) is owned by each view,
// so future views can opt into different layouts without prop drilling.
import ToastHost from '@/components/ui/ToastHost.vue';
</script>

<template>
  <RouterView />
  <ToastHost />
</template>
