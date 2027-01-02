const appearance = document.querySelector('#theme');
const status = document.querySelector('#action-status');
const pin = document.querySelector('#pin-island');
const choiceStatus = document.querySelector('#choice-status');
const voiceChoices = document.querySelector('#voice-choices');
const resetFilter = document.querySelector('#reset-filter');
const openDialog = document.querySelector('#open-dialog');
const dialog = document.querySelector('#notes-dialog');
let dialogOpener = null;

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
<<<<<<< HEAD

voiceChoices.addEventListener('change', event => {
  if (event.target instanceof HTMLInputElement && event.target.name === 'voice-source') {
    choiceStatus.value = `Selected voice source: ${event.target.value}`;
  }
});

resetFilter.addEventListener('click', () => {
  status.value = 'Filter reset in the example.';
});

openDialog.addEventListener('click', () => {
  dialogOpener = openDialog;
  dialog.showModal();
  document.querySelector('#close-dialog-top').focus();
});

for (const id of ['close-dialog-top', 'cancel-dialog', 'done-dialog']) {
  document.getElementById(id).addEventListener('click', () => dialog.close());
}

dialog.addEventListener('close', () => {
  if (dialogOpener && document.contains(dialogOpener)) dialogOpener.focus();
  dialogOpener = null;
});
||||||| 5d0509b
=======

const bold = document.querySelector('#preview-bold');
bold.addEventListener('change', () => {
  document.body.dataset.studyBold = String(bold.checked);
});
>>>>>>> pr108
