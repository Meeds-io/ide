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
  <div>
    <exo-drawer
      id="pageResourceDrawer"
      ref="drawer"
      v-model="drawer"
      :loading="loading"
      :right="!$vuetify.rtl"
      eager
      allow-expand
      @closed="reset">
      <template #title>
        <span>{{ $t('siteManagement.staticResource.label.addResource') }}</span>
      </template>
      <template v-if="drawer" #content>
        <div class="ma-4">
          <div>{{ $t('siteManagement.staticResource.label.customizePageStyles') }}</div>
          <div class="text-header pt-4">
            {{ $t('siteManagement.staticResource.label.page') }}
          </div>
          <div class="d-flex align-center pt-2">
            <v-icon size="20" class="icon-default-color me-2">{{ pageIcon }}</v-icon>
            <span class="text-truncate">{{ pageLabel }}</span>
          </div>
          <template v-if="loaded">
            <page-resource-list
              v-for="type in types"
              :key="type.name"
              :class="`page-resource-list-${type.name.toLowerCase()}`"
              :title="type.title"
              :add-label="type.addLabel"
              :resources="resources[type.name]"
              @add="add(type.name)"
              @edit="edit"
              @remove="remove"
              @toggle="toggle"
              @reorder="$set(resources, type.name, $event)" />
          </template>
        </div>
      </template>
      <template #footer>
        <div class="d-flex">
          <v-spacer />
          <v-btn
            class="btn page-resource-cancel"
            @click="close">
            {{ $t('siteManagement.staticResource.label.cancel') }}
          </v-btn>
          <v-btn
            :disabled="!modified"
            :loading="saving"
            class="btn btn-primary page-resource-apply ms-2"
            @click="apply">
            {{ $t('siteManagement.staticResource.label.apply') }}
          </v-btn>
        </div>
      </template>
    </exo-drawer>
    <site-management-static-resource-form-drawer
      ref="formDrawer"
      local
      @save="saveLocally" />
  </div>
</template>
<script>
const ERROR_LABELS = {
  'pageResource.nameMandatory': 'siteManagement.staticResource.PageResourceNameMandatory',
  'pageResource.contentMandatory': 'siteManagement.staticResource.PageResourceContentMandatory',
};

export default {
  data: () => ({
    drawer: false,
    loading: false,
    loaded: false,
    saving: false,
    canEditJs: false,
    navigationNode: null,
    pageRef: null,
    resources: {CSS: [], JS: []},
    removedIds: [],
    originalContent: null,
    editedResource: null,
    lastKey: 0,
  }),
  computed: {
    pageLabel() {
      return this.navigationNode?.label;
    },
    pageIcon() {
      return this.navigationNode?.icon || 'fas fa-file';
    },
    types() {
      const types = [{
        name: 'CSS',
        title: this.$t('siteManagement.staticResource.label.cssFiles'),
        addLabel: this.$t('siteManagement.staticResource.label.addCss'),
      }];
      if (this.canEditJs) {
        types.push({
          name: 'JS',
          title: this.$t('siteManagement.staticResource.label.jsFiles'),
          addLabel: this.$t('siteManagement.staticResource.label.addJs'),
        });
      }
      return types;
    },
    content() {
      return JSON.stringify([...this.resources.CSS, ...this.resources.JS].map(resource => ({
        id: resource.id,
        type: resource.type,
        css: resource.css,
        js: resource.js,
        properties: {
          resourceName: resource.properties.resourceName,
          position: resource.properties.position || '',
          enabled: resource.properties.enabled,
        },
      })));
    },
    modified() {
      return this.loaded && this.content !== this.originalContent;
    },
  },
  created() {
    this.$root.$on('open-page-resource-drawer', this.open);
  },
  beforeDestroy() {
    this.$root.$off('open-page-resource-drawer', this.open);
  },
  methods: {
    open(navigationNode, pageRef) {
      this.reset();
      this.navigationNode = navigationNode;
      this.pageRef = pageRef;
      this.$refs.drawer.open();
      this.loading = true;
      return this.$pageResourceService.getPageResources(pageRef)
        .then(pageResources => {
          // Another page may have been opened meanwhile
          if (pageRef === this.pageRef) {
            this.init(pageResources);
          }
        })
        .catch(() => {
          if (pageRef === this.pageRef) {
            this.$root.$emit('alert-message', this.$t('siteManagement.staticResource.PageResourcesLoadError'), 'error');
            this.close();
          }
        })
        .finally(() => {
          if (pageRef === this.pageRef || !this.pageRef) {
            this.loading = false;
          }
        });
    },
    init(pageResources) {
      const resources = pageResources.resources.map(this.withKey);
      this.resources = {
        CSS: resources.filter(resource => resource.type === 'CSS'),
        JS: resources.filter(resource => resource.type === 'JS'),
      };
      this.canEditJs = pageResources.canEditJs;
      this.originalContent = this.content;
      this.loaded = true;
    },
    reset() {
      this.loaded = false;
      this.canEditJs = false;
      this.navigationNode = null;
      this.pageRef = null;
      this.resources = {CSS: [], JS: []};
      this.removedIds = [];
      this.originalContent = null;
      this.editedResource = null;
    },
    close() {
      this.$refs.drawer.close();
    },
    withKey(resource) {
      this.lastKey++;
      return {...resource, key: this.lastKey};
    },
    add(type) {
      this.editedResource = null;
      this.$refs.formDrawer.open({resourceType: type.toLowerCase()});
    },
    edit(resource) {
      this.editedResource = resource;
      this.$refs.formDrawer.open(resource);
    },
    saveLocally(resource) {
      if (this.editedResource) {
        this.replace(this.editedResource, {
          ...this.editedResource,
          css: resource.css,
          js: resource.js,
          properties: {
            ...resource.properties,
            enabled: this.editedResource.properties.enabled,
          },
        });
      } else {
        this.resources[resource.type].push(this.withKey({
          ...resource,
          properties: {
            ...resource.properties,
            enabled: 'true',
          },
        }));
      }
    },
    toggle(resource, enabled) {
      this.replace(resource, {
        ...resource,
        properties: {
          ...resource.properties,
          enabled: String(enabled),
        },
      });
    },
    replace(resource, newResource) {
      this.$set(this.resources, resource.type, this.resources[resource.type]
        .map(item => (item.key === resource.key && newResource || item)));
    },
    remove(resource) {
      this.$set(this.resources, resource.type, this.resources[resource.type]
        .filter(item => item.key !== resource.key));
      if (resource.id) {
        this.removedIds.push(resource.id);
      }
    },
    apply() {
      const pageRef = this.pageRef;
      this.saving = true;
      return this.$pageResourceService.savePageResources(pageRef, JSON.parse(this.content), this.removedIds)
        .then(() => {
          this.$root.$emit('alert-message', this.$t('siteManagement.staticResource.PageResourcesSaveSuccess'), 'success');
          // Another page may have been opened meanwhile
          if (pageRef === this.pageRef) {
            this.close();
          }
        })
        .catch(e => this.$root.$emit('alert-message', this.$t(ERROR_LABELS[e.message] || 'siteManagement.staticResource.PageResourcesSaveError'), 'error'))
        .finally(() => this.saving = false);
    },
  },
};
</script>
