const allowedTags = new Set([
  'br',
  'div',
  'em',
  'i',
  'li',
  'ol',
  'p',
  'span',
  'strong',
  'sub',
  'sup',
  'table',
  'tbody',
  'td',
  'th',
  'thead',
  'tr',
  'u',
  'ul',
  'img',
])

const allowedAttrs = {
  img: new Set(['src', 'alt', 'title', 'width', 'height']),
  td: new Set(['colspan', 'rowspan']),
  th: new Set(['colspan', 'rowspan']),
}

export function sanitizeHtml(html) {
  if (!html) {
    return ''
  }
  if (typeof DOMParser === 'undefined') {
    return escapeHtml(html)
  }
  const parser = new DOMParser()
  const doc = parser.parseFromString(`<div>${html}</div>`, 'text/html')
  sanitizeNode(doc.body)
  return doc.body.firstElementChild?.innerHTML || ''
}

function sanitizeNode(node) {
  const nodeTypes = node.ownerDocument?.defaultView?.Node
  const textNode = nodeTypes?.TEXT_NODE || 3
  const elementNode = nodeTypes?.ELEMENT_NODE || 1

  for (const child of Array.from(node.childNodes)) {
    if (child.nodeType === textNode) {
      continue
    }
    if (child.nodeType !== elementNode) {
      child.remove()
      continue
    }
    const tag = child.tagName.toLowerCase()
    if (tag === 'script' || tag === 'style') {
      child.remove()
      continue
    }
    if (!allowedTags.has(tag)) {
      sanitizeNode(child)
      child.replaceWith(...Array.from(child.childNodes))
      continue
    }
    sanitizeElement(child, tag)
    sanitizeNode(child)
  }
}

function sanitizeElement(element, tag) {
  for (const attr of Array.from(element.attributes)) {
    const name = attr.name.toLowerCase()
    const allowed = allowedAttrs[tag]?.has(name)
    if (!allowed || name.startsWith('on')) {
      element.removeAttribute(attr.name)
      continue
    }
    if (name === 'src') {
      const safeSrc = normalizeImageSrc(attr.value)
      if (!safeSrc) {
        element.remove()
        return
      }
      element.setAttribute('src', safeSrc)
    }
    if ((name === 'width' || name === 'height') && !/^\d{1,4}$/.test(attr.value)) {
      element.removeAttribute(attr.name)
    }
  }
  if (tag === 'img' && !element.getAttribute('src')) {
    element.remove()
  }
}

function normalizeImageSrc(value) {
  const trimmed = stripQuestionBankImageNoise(String(value || '').trim())
  if (isEditorPlaceholderImage(trimmed)) {
    return null
  }
  if (isSafeDataImage(trimmed)) {
    return trimmed
  }
  if (trimmed.startsWith('/ananas/latex/')) {
    return `/api/v1/assets/image-proxy?url=${encodeURIComponent(`https://mooc1.chaoxing.com${trimmed}`)}`
  }
  try {
    const url = new URL(trimmed, window.location.origin)
    if (url.protocol !== 'http:' && url.protocol !== 'https:') {
      return null
    }
    normalizeQuestionBankImageUrl(url)
    if (url.origin === window.location.origin) {
      return `${url.pathname}${url.search}${url.hash}`
    }
    return `/api/v1/assets/image-proxy?url=${encodeURIComponent(url.href)}`
  } catch {
    return null
  }
}

function stripQuestionBankImageNoise(value) {
  const markerIndex = value.indexOf('#pskt#')
  if (markerIndex >= 0) {
    return value.slice(0, markerIndex)
  }
  return value
}

function normalizeQuestionBankImageUrl(url) {
  if (url.hostname.toLowerCase() === 'p.ananas.chaoxing.com') {
    url.protocol = 'http:'
  }
}

function isEditorPlaceholderImage(value) {
  return (
    /^\/js\/editor\d+\/themes\/default\/images\/spacer\.gif/i.test(value) ||
    /^\/js\/editor\d+\/dialogs\/attachment_new\/fileTypeImages\//i.test(value)
  )
}

function isSafeDataImage(value) {
  return /^data:image\/(?:png|jpe?g|gif|webp);base64,[a-z0-9+/=\s]+$/i.test(value)
}

function escapeHtml(value) {
  return String(value)
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&#039;')
}
