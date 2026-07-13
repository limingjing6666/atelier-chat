<script setup>
// Root app shell. Just renders the current route.
// Layout chrome (header / footer / nav) is owned by each view,
// so future views can opt into different layouts without prop drilling.
</script>

<template>
  <RouterView />
</template>