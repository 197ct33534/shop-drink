const selectionKey = values => JSON.stringify([...values].sort())

export function getOptionGroups(product) {
  return (product.productAttr ?? []).map(group => ({
    id: group.id,
    label: group.attrName,
    values: group.attrValueArr ?? [],
  }))
}

export function resolveSelection(product, groups, selections) {
  if (selections.length !== groups.length ||
      groups.some((group, index) => !group.values.includes(selections[index]))) return null

  const variants = Object.entries(product.productValue ?? {})
  if (!groups.length && !variants.length) return product

  // The API sorts SKU labels using a Java collator. Compare the same multiset of labels.
  const key = selectionKey(selections)
  const matches = variants.filter(([sku]) => selectionKey(sku ? sku.split(',') : []) === key)
  return matches.length === 1 ? matches[0][1] : null
}
