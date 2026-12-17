export function bindQuestionImageFallback(root) {
  if (!root) {
    return
  }
  const images = root.querySelectorAll?.('.question-html img') || []
  images.forEach((image) => {
    if (image.dataset.fallbackBound === 'true') {
      return
    }
    image.dataset.fallbackBound = 'true'
    image.addEventListener('error', () => {
      image.classList.add('image-load-failed')
      image.setAttribute('aria-hidden', 'true')
    })
    if (image.complete && image.naturalWidth === 0) {
      image.classList.add('image-load-failed')
      image.setAttribute('aria-hidden', 'true')
    }
  })
}
