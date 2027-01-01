const appearance = document.querySelector('#theme');
const status = document.querySelector('#action-status');
const pin = document.querySelector('#pin-island');

appearance.addEventListener('change', () => {
  document.body.dataset.theme = appearance.value;
});

for (const id of ['open-island', 'long-action']) {
  document.getElementById(id).addEventListener('click', () => {
    status.value = 'Island opened in the example.';
  });
}

pin.addEventListener('click', () => {
  const pressed = pin.getAttribute('aria-pressed') !== 'true';
  pin.setAttribute('aria-pressed', String(pressed));
  status.value = pressed ? 'Island pinned in the example.' : 'Island unpinned in the example.';
});

const bold = document.querySelector('#preview-bold');
bold.addEventListener('change', () => {
  document.body.dataset.studyBold = String(bold.checked);
});
