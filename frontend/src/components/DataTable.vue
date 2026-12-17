<script setup>
defineProps({
  columns: {
    type: Array,
    default: () => [],
  },
  rows: {
    type: Array,
    default: () => [],
  },
  rowKey: {
    type: String,
    default: '',
  },
  rowClass: {
    type: Function,
    default: null,
  },
  emptyText: {
    type: String,
    default: '暂无数据',
  },
})

function resolveKey(row, index, rowKey) {
  if (rowKey && row?.[rowKey] !== undefined && row?.[rowKey] !== null) {
    return row[rowKey]
  }
  return row?.id ?? row?.userId ?? row?.studentId ?? row?.teacherId ?? row?.rank ?? row?.key ?? index
}
</script>

<template>
  <div class="table-wrap">
    <table class="editorial-table">
      <thead>
        <tr>
          <th v-for="column in columns" :key="column.key" :style="column.width ? { width: column.width } : null">
            {{ column.label }}
          </th>
        </tr>
      </thead>
      <tbody v-if="rows.length">
        <tr
          v-for="(row, index) in rows"
          :key="resolveKey(row, index, rowKey)"
          :class="rowClass ? rowClass(row) : ''"
        >
          <td v-for="column in columns" :key="column.key" :data-label="column.label">
            <div class="cell-value">
              <slot :name="`cell-${column.key}`" :row="row">
                {{ row[column.key] ?? '–' }}
              </slot>
            </div>
          </td>
        </tr>
      </tbody>
      <tbody v-else>
        <tr class="empty-row">
          <td :colspan="columns.length" class="empty-cell">
            {{ emptyText }}
          </td>
        </tr>
      </tbody>
    </table>
  </div>
</template>

<style scoped>
.table-wrap {
  width: 100%;
  overflow-x: auto;
}

.editorial-table {
  width: 100%;
  border-collapse: collapse;
  border-top: 1px solid var(--ink);
  border-bottom: 1px solid var(--rule);
}

.editorial-table th,
.editorial-table td {
  padding: 12px 10px;
  border-bottom: 1px solid var(--rule);
  text-align: left;
  vertical-align: middle;
  font-size: 14px;
}

.editorial-table th {
  background: var(--paper-subtle);
  color: var(--ink-2);
  font-size: 12px;
  font-weight: 800;
  white-space: nowrap;
}

.editorial-table tbody tr:last-child td {
  border-bottom: 0;
}

.editorial-table tbody tr:not(.empty-row):hover {
  background: var(--paper-subtle);
}

.editorial-table tbody tr.is-self {
  background: var(--paper-subtle);
}

.editorial-table tbody tr.is-self td:first-child {
  box-shadow: inset 3px 0 0 var(--ink);
}

.cell-value {
  min-width: 0;
}

.empty-cell {
  padding: 28px 12px !important;
  text-align: center !important;
  color: var(--ink-2);
  font-size: 13px;
}

@media (max-width: 720px) {
  .table-wrap {
    overflow: visible;
  }

  .editorial-table,
  .editorial-table thead,
  .editorial-table tbody,
  .editorial-table tr,
  .editorial-table td {
    display: block;
    width: 100%;
  }

  .editorial-table thead {
    display: none;
  }

  .editorial-table tbody tr:not(.empty-row) {
    padding: 12px 0;
    border-bottom: 1px solid var(--rule);
  }

  .editorial-table tbody tr.is-self {
    padding: 12px 10px;
    border-left: 3px solid var(--ink);
  }

  .editorial-table tbody tr.is-self td:first-child {
    box-shadow: none;
  }

  .editorial-table td {
    display: flex;
    align-items: flex-start;
    justify-content: space-between;
    gap: 12px;
    padding: 6px 0;
    border-bottom: 0;
  }

  .editorial-table td[data-label]::before {
    content: attr(data-label);
    flex: 0 0 76px;
    font-size: 12px;
    font-weight: 700;
    color: var(--ink-2);
  }

  .cell-value {
    flex: 1;
    display: flex;
    justify-content: flex-end;
    text-align: right;
    word-break: break-word;
  }

  .empty-row td {
    display: block;
  }
}
</style>
