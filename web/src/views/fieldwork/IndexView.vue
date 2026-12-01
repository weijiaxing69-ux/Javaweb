<script setup>
import ModuleIntro from '../../components/common/ModuleIntro.vue'
import modules from '../../config/modules.json'
const module = modules.find(item => item.key === 'fieldwork')
</script>
<template><ModuleIntro :module="module" /></template>
