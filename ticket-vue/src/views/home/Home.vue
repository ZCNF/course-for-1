<script setup lang="ts">
  import Aside from "../../components/Aside.vue"
  import Header from "../../components/Header.vue"
  import { RouterView } from 'vue-router';
</script>

<template>
  <div class="common-layout">
    <el-container style="height: 100vh;">
      <el-aside width="200px"><Aside /></el-aside>
      <el-container>
        <el-header><Header /></el-header>
        <el-main class="main-content"><RouterView /></el-main>
      </el-container>
    </el-container>
  </div>
</template>

<style scoped>
.main-content {
  background: #f0f2f5;
  padding: 20px;
  overflow-y: auto;
}
</style>

