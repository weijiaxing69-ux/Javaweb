<script setup>
import ModuleIntro from '../../../components/ModuleIntro.vue'
import modules from '../../../config/modules.json'
const module = modules.find(item => item.key === 'community')
</script>
<template><ModuleIntro :module="module" /></template>
