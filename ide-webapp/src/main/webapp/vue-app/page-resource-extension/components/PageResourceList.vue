<!--
 This file is part of the Meeds project (https://meeds.io/).

 Copyright (C) 2020 - 2026 Meeds Association contact@meeds.io

 This program is free software; you can redistribute it and/or
 modify it under the terms of the GNU Lesser General Public
 License as published by the Free Software Foundation; either
 version 3 of the License, or (at your option) any later version.
 This program is distributed in the hope that it will be useful,
 but WITHOUT ANY WARRANTY; without even the implied warranty of
 MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 Lesser General Public License for more details.

 You should have received a copy of the GNU Lesser General Public License
 along with this program; if not, write to the Free Software Foundation,
 Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
-->
<template>
  <div class="page-resource-list">
    <div class="d-flex pb-2 pt-4 align-center text-start">
      <div class="font-weight-bold flex-grow-1">
        {{ title }}
      </div>
      <v-btn
        :title="addLabel"
        :aria-label="addLabel"
        class="page-resource-add"
        icon
        dark
        @click="$emit('add')">
        <v-icon size="20" class="primary">fas fa-plus</v-icon>
      </v-btn>
    </div>
    <draggable
      :value="resources"
      handle=".page-resource-handle"
      @input="$emit('reorder', $event)">
      <div
        v-for="(resource, index) in resources"
        :key="resource.key"
        class="page-resource-item d-flex align-center text-start border-color border-radius ps-2 mb-2">
        <v-btn
          :title="$t('siteManagement.staticResource.label.reorder')"
          :aria-label="$t('siteManagement.staticResource.label.reorderFile', {0: resource.properties.resourceName})"
          class="page-resource-handle flex-shrink-0"
          icon
          @keydown.up.prevent="move(index, -1)"
          @keydown.down.prevent="move(index, 1)">
          <v-icon size="16" class="icon-default-color">fas fa-grip-vertical</v-icon>
        </v-btn>
        <div class="text-truncate flex-grow-1 px-2">
          {{ resource.properties.resourceName }}
        </div>
        <v-switch
          :ref="`switch${resource.key}`"
          :input-value="resource.properties.enabled === 'true'"
          :aria-label="$t('siteManagement.staticResource.label.enableFile', {0: resource.properties.resourceName})"
          :ripple="false"
          class="page-resource-switch flex-shrink-0 my-0"
          color="primary"
          hide-details
          @change="toggle(resource, !!$event)" />
        <v-btn
          :title="$t('siteManagement.staticResource.label.edit')"
          :aria-label="$t('siteManagement.staticResource.label.editFile', {0: resource.properties.resourceName})"
          class="page-resource-edit flex-shrink-0"
          icon
          @click="$emit('edit', resource)">
          <v-icon size="16" class="icon-default-color">fas fa-edit</v-icon>
        </v-btn>
        <v-btn
          :title="$t('siteManagement.staticResource.label.delete')"
          :aria-label="$t('siteManagement.staticResource.label.deleteFile', {0: resource.properties.resourceName})"
          class="page-resource-delete flex-shrink-0"
          icon
          @click="$emit('remove', resource)">
          <v-icon size="16" class="error-color">fas fa-trash</v-icon>
        </v-btn>
      </div>
    </draggable>
  </div>
</template>
<script>
export default {
  props: {
    title: {
      type: String,
      default: null,
    },
    addLabel: {
      type: String,
      default: null,
    },
    resources: {
      type: Array,
      default: () => [],
    },
  },
  methods: {
    toggle(resource, enabled) {
      this.$emit('toggle', resource, enabled);
      // Vuetify's switch leaves its input's native checked state stale after a
      // click, and a screen reader announces that one: set it once the click is over
      window.setTimeout(() => {
        const input = this.$refs[`switch${resource.key}`]?.[0]?.$el?.querySelector?.('input');
        if (input) {
          input.checked = enabled;
        }
      });
    },
    move(index, offset) {
      const target = index + offset;
      if (target < 0 || target >= this.resources.length) {
        return;
      }
      const resources = this.resources.slice();
      resources.splice(target, 0, ...resources.splice(index, 1));
      this.$emit('reorder', resources);
    },
  },
};
</script>
