// YSAICDS Vault - UI Render Engine
import { VaultDB, hashPassword, sortFacultyBySeniority, parsePositiveSeniorityOrder } from './db.js?v=49';
import { VaultStorage } from './storage.js?v=2';

function loadScript(url) {
  return new Promise((resolve, reject) => {
    if (document.querySelector(`script[src="${url}"]`)) {
      resolve();
      return;
    }
    const script = document.createElement('script');
    script.src = url;
    if (url.startsWith('http://') || url.startsWith('https://')) {
      script.crossOrigin = 'anonymous';
    }
    script.onload = () => resolve();
    script.onerror = () => reject(new Error(`Failed to load external library: ${url}. Please check your internet connection.`));
    document.head.appendChild(script);
  });
}
import { Auth } from './auth.js?v=48';
import { renderUserManagementView, bindUserManagementEvents, renderStudentPortalView, escHtml } from './user-management.js?v=5';
import { buildAllFacultySummaries, computeFacultyStudentSummary, doesFacultyMatchSession } from './faculty-mapping.js?v=1';
import { ExcelEngine, SCHEMAS } from './excel.js?v=23';
import { SmartDocumentClassifier, DOCUMENT_SLOT_DEFINITIONS, FIELD_DESTINATION_MAP, VAULT_SLOT_FOLDER_MAP } from './phd-classifier.js?v=43';

// Document Helper Functions (Show, Print, Download & AI Auto-Extraction)

// Helper to read File as Base64 data URL
export function readFileAsBase64(file) {
  return new Promise((resolve, reject) => {
    if (!file) {
      resolve('');
      return;
    }
    const reader = new FileReader();
    reader.onload = () => resolve(reader.result);
    reader.onerror = (err) => reject(err);
    reader.readAsDataURL(file);
  });
}
window.readFileAsBase64 = readFileAsBase64;

// Helper to convert base64 data URL to Blob
function dataURLtoBlob(dataurl) {
  if (!dataurl) return null;
  let mime = 'application/pdf'; // fallback
  let base64Part = dataurl;
  
  if (dataurl.startsWith('data:')) {
    const parts = dataurl.split(',');
    const mimeMatch = parts[0].match(/:(.*?);/);
    if (mimeMatch) mime = mimeMatch[1];
    base64Part = parts[1];
  } else {
    if (dataurl.startsWith('JVBERi')) {
      mime = 'application/pdf';
    } else if (dataurl.startsWith('/9j/')) {
      mime = 'image/jpeg';
    } else if (dataurl.startsWith('iVBORw0KGgo')) {
      mime = 'image/png';
    }
  }
  
  try {
    const bstr = atob(base64Part);
    let n = bstr.length;
    const u8arr = new Uint8Array(n);
    while (n--) {
      u8arr[n] = bstr.charCodeAt(n);
    }
    return new Blob([u8arr], { type: mime });
  } catch (e) {
    console.error('Failed to parse base64 file data:', e);
    return null;
  }
}

// Global document cache — buttons store a short cache key instead of raw base64 in onclick attributes
window._vaultDocCache = {};
window._vaultDocCacheCounter = 0;
window.cacheDoc = function(fileData, fileName) {
  const key = 'doc_' + (++window._vaultDocCacheCounter);
  window._vaultDocCache[key] = { fileData, fileName };
  return key;
};
window.viewDocByKey   = function(key) { const e = window._vaultDocCache[key]; if (e) window.viewDocument(e.fileData, e.fileName); };
window.printDocByKey  = function(key) { const e = window._vaultDocCache[key]; if (e) window.printDocument(e.fileData, e.fileName); };
window.downloadDocByKey = function(key) { const e = window._vaultDocCache[key]; if (e) window.downloadDocument(e.fileData, e.fileName); };

// 1. Show Document: Open the document in an in-app viewer (supports inline Base64 & private Supabase Storage)
window.viewDocument = async function(fileData, fileName = 'Document') {
  if (!fileData) {
    alert('Document data is empty or invalid.');
    return;
  }

  try {
    const blob = await VaultStorage.resolveToBlob(fileData);
    if (!blob) {
      alert('Failed to parse document data.');
      return;
    }

    const blobUrl = URL.createObjectURL(blob);
    const isImage = blob.type.startsWith('image/');
    const isPDF = blob.type === 'application/pdf';

    if (isPDF) {
      window.open(blobUrl, '_blank');
      return;
    }

    const docCacheKey = window.cacheDoc(fileData, fileName);
    let viewerHtml = '';
    if (isImage) {
      const imgSrc = await VaultStorage.resolveToDataUrl(fileData);
      viewerHtml = `
        <div class="flex flex-column align-center justify-center p-3 gap-3" style="background-color: var(--background); border-radius: var(--radius-md);">
          <div class="flex gap-2 align-center justify-center p-2 flex-wrap" style="background-color: var(--surface); border: 1px solid var(--border); border-radius: var(--radius-sm); width: 100%;">
            <button class="btn btn-secondary btn-sm" onclick="const img = document.getElementById('view-zoom-img'); const zoom = Math.max(0.4, parseFloat(img.dataset.zoom) - 0.2); img.dataset.zoom = zoom; img.style.transform = 'scale(' + zoom + ') rotate(' + img.dataset.rotate + 'deg)';" title="Zoom Out">
              <i class="fas fa-search-minus"></i> Zoom Out
            </button>
            <button class="btn btn-secondary btn-sm" onclick="const img = document.getElementById('view-zoom-img'); img.dataset.zoom = '1'; img.dataset.rotate = '0'; img.style.transform = 'scale(1) rotate(0deg)';" title="Reset">
              Reset
            </button>
            <button class="btn btn-secondary btn-sm" onclick="const img = document.getElementById('view-zoom-img'); const zoom = parseFloat(img.dataset.zoom) + 0.2; img.dataset.zoom = zoom; img.style.transform = 'scale(' + zoom + ') rotate(' + img.dataset.rotate + 'deg)';" title="Zoom In">
              <i class="fas fa-search-plus"></i> Zoom In
            </button>
            <button class="btn btn-secondary btn-sm" onclick="const img = document.getElementById('view-zoom-img'); const rot = (parseInt(img.dataset.rotate) + 90) % 360; img.dataset.rotate = rot; img.style.transform = 'scale(' + img.dataset.zoom + ') rotate(' + rot + 'deg)';" title="Rotate">
              <i class="fas fa-redo"></i> Rotate
            </button>
            <button class="btn btn-secondary btn-sm" onclick="document.getElementById('view-img-container').requestFullscreen ? document.getElementById('view-img-container').requestFullscreen() : null;" title="Fullscreen">
              <i class="fas fa-expand"></i> Fullscreen
            </button>
            ${Auth.hasPermission('vault.print') ? `
              <button class="btn btn-primary btn-sm" onclick="window.printDocByKey('${docCacheKey}')" title="Print">
                <i class="fas fa-print"></i> Print
              </button>
            ` : ''}
          </div>
          
          <div id="view-img-container" class="flex align-center justify-center overflow-auto" style="max-height: 480px; width: 100%; min-height: 250px; background-color: #f1f5f9; border-radius: var(--radius-sm); border: 1px solid var(--border);">
            <img id="view-zoom-img" src="${imgSrc}" data-zoom="1" data-rotate="0" style="max-width: 100%; transition: transform 0.2s ease; transform-origin: center center;" />
          </div>
        </div>
      `;
    } else {
      viewerHtml = `
        <div class="text-center p-5 flex flex-column align-center justify-center gap-3">
          <i class="fas fa-file-alt text-muted" style="font-size: 5rem;"></i>
          <h3>Document Viewer</h3>
          <p class="text-muted" style="max-width: 360px; margin: 0 auto;">In-app previews are supported for PDFs and Images. For other document formats, please download or print the file directly.</p>
          <div class="flex gap-2 justify-center" style="margin-top: 1rem;">
            ${Auth.hasPermission('vault.print') ? `
              <button class="btn btn-secondary" onclick="window.printDocByKey('${docCacheKey}')">
                <i class="fas fa-print"></i> Print Document
              </button>
            ` : ''}
            ${(Auth.hasPermission('vault.download') || Auth.hasPermission('phd.docs.download') || Auth.hasPermission('students.docs.download') || Auth.hasPermission('faculty.docs.download') || Auth.hasPermission('templates.download')) ? `
              <button class="btn btn-primary" onclick="window.downloadDocByKey('${docCacheKey}')">
                <i class="fas fa-download"></i> Download Original
              </button>
            ` : ''}
          </div>
        </div>
      `;
    }

    const modal = document.getElementById('app-modal');
    if (modal) {
      document.getElementById('modal-title-text').innerText = fileName;
      document.getElementById('modal-body-content').innerHTML = viewerHtml;
      modal.classList.remove('d-none');
      modal.classList.add('active');

      const closeBtn = document.getElementById('modal-close-icon') || modal.querySelector('.close-modal');
      if (closeBtn) {
        closeBtn.onclick = () => {
          modal.classList.remove('active');
          URL.revokeObjectURL(blobUrl);
        };
      }
    } else {
      alert('Document modal element is missing in page.');
    }
  } catch (err) {
    alert(err?.message || 'Unable to display document.');
  }
};

// 2. Print Document: Open system print dialog
window.printDocument = async function(fileData, fileName = 'Document') {
  if (!Auth.hasPermission('vault.print')) {
    alert('Access Denied: You do not have permission to print documents.');
    return;
  }
  if (!fileData) {
    alert('Document data is empty or invalid.');
    return;
  }

  try {
    const blob = await VaultStorage.resolveToBlob(fileData);
    if (!blob) {
      alert('Failed to parse document data for printing.');
      return;
    }

    const blobUrl = URL.createObjectURL(blob);

    if (blob.type === 'application/pdf') {
      const iframe = document.createElement('iframe');
      iframe.style.position = 'fixed';
      iframe.style.right = '0';
      iframe.style.bottom = '0';
      iframe.style.width = '0';
      iframe.style.height = '0';
      iframe.style.border = '0';
      iframe.src = blobUrl;
      document.body.appendChild(iframe);

      iframe.onload = () => {
        iframe.contentWindow.focus();
        iframe.contentWindow.print();
        setTimeout(() => {
          document.body.removeChild(iframe);
          URL.revokeObjectURL(blobUrl);
        }, 3000);
      };
    } else if (blob.type.startsWith('image/')) {
      const imgDataUrl = await VaultStorage.resolveToDataUrl(fileData);
      const printWindow = window.open('', '_blank');
      printWindow.document.write(`
        <html>
          <head>
            <title>${fileName}</title>
            <style>
              body { margin: 0; display: flex; align-items: center; justify-content: center; height: 100vh; }
              img { max-width: 100%; max-height: 100%; object-fit: contain; }
              @media print {
                img { max-width: 100%; max-height: 100%; page-break-inside: avoid; }
              }
            </style>
          </head>
          <body>
            <img src="${imgDataUrl}" />
            <script>
              window.onload = function() {
                window.print();
                setTimeout(() => window.close(), 1000);
              };
            </script>
          </body>
        </html>
      `);
      printWindow.document.close();
      URL.revokeObjectURL(blobUrl);
    } else {
      const printWindow = window.open('', '_blank');
      printWindow.document.write(`
        <html>
          <head>
            <title>${fileName}</title>
          </head>
          <body>
            <h2>${fileName}</h2>
            <hr>
            <p>Cannot render print layout for non-PDF/non-image document. Please download the file to print.</p>
          </body>
        </html>
      `);
      printWindow.document.close();
      printWindow.print();
      URL.revokeObjectURL(blobUrl);
    }
  } catch (err) {
    alert(err?.message || 'Unable to print document.');
  }
};

// 3. Download Document: Download the original file
window.downloadDocument = async function(fileData, fileName = 'Document') {
  if (!(
    Auth.hasPermission('vault.download') ||
    Auth.hasPermission('phd.docs.download') ||
    Auth.hasPermission('students.docs.download') ||
    Auth.hasPermission('faculty.docs.download') ||
    Auth.hasPermission('templates.download')
  )) {
    alert('Access Denied: You do not have permission to download documents.');
    return;
  }
  if (!fileData) {
    alert('Document data is empty.');
    return;
  }

  try {
    const blob = await VaultStorage.resolveToBlob(fileData);
    if (!blob) {
      alert('Failed to download document.');
      return;
    }
    const blobUrl = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = blobUrl;
    link.download = fileName;
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    setTimeout(() => URL.revokeObjectURL(blobUrl), 2000);
  } catch (err) {
    alert(err?.message || 'Failed to download document.');
  }
};

// 4. Delete Scholar Document helper
window.deleteScholarDocument = async function(docKey) {
  if (!Auth.hasPermission('phd.docs.delete')) {
    if (window.appController) window.appController.showToast('Access Denied: You do not have permission to delete PhD documents.', 'danger');
    return;
  }
  if (!confirm('Are you sure you want to delete this document from the candidate dossier?')) return;
  try {
    const regNo = window.appController ? window.appController.selectedPhdRegNo : null;
    if (!regNo) return;
    const p = await VaultDB.get('students', regNo);
    if (!p) return;

    if (p.vault && p.vault[docKey]) {
      if (p.vault[docKey].fileBase64) await VaultStorage.deleteFile(p.vault[docKey].fileBase64);
      delete p.vault[docKey];
    }

    if (docKey === 'guideLetter' || docKey === 'racCommitteeOrder') {
      p.guideAllocationLetter = '';
      p.racCommitteeOrder = '';
      if (p.vault) {
        delete p.vault.guideLetter;
        delete p.vault.racCommitteeOrder;
      }
    } else if (docKey === 'revisedCommitteeOrder') {
      if (p.vault) delete p.vault.revisedCommitteeOrder;
    } else if (docKey === 'synopsisNotice') {
      p.synopsisNotice = '';
    } else if (docKey === 'synopsisSubmission') {
      p.synopsisSubmission = '';
    } else if (docKey === 'synopsisApproval') {
      p.synopsisApproval = '';
    } else if (docKey === 'progressReportNotice') {
      p.progressReportNotice = '';
    } else if (docKey === 'preThesisNotice') {
      p.preThesisNotice = '';
    } else if (docKey === 'preThesisSubmission') {
      p.preThesisSubmission = '';
    } else if (docKey === 'preThesisApproval') {
      p.preThesisApproval = '';
    } else if (docKey === 'finalThesisNotice') {
      p.finalThesisNotice = '';
    } else if (docKey === 'finalThesisSubmission') {
      p.thesisSubmission = '';
    } else if (docKey === 'finalThesisApproval') {
      p.thesisApproval = '';
    } else if (docKey === 'noDues') {
      p.noDuesCleared = false;
      p.noDuesFile = '';
      p.noDues = '';
    } else if (docKey === 'plagiarismReport') {
      p.plagiarismFile = '';
    } else if (docKey === 'feeReceipt') {
      p.feeSlipFile = '';
    } else if (docKey === 'customDocument') {
      if (Array.isArray(p.vaultFiles) && p.vaultFiles.length > 0) {
        p.vaultFiles.pop();
      }
    }

    if (!Array.isArray(p.modifications)) p.modifications = [];
    const session = Auth.getCurrentSession();
    p.modifications.unshift({
      date: new Date().toISOString().split('T')[0],
      timestamp: new Date().toISOString(),
      type: 'DOCUMENT_DELETED',
      description: `Deleted document from vault slot '${docKey}'.`,
      modifiedBy: session.name || session.username || 'Admin'
    });

    await VaultDB.put('students', p);
    await VaultDB.addLog(session.username, session.name, 'DELETE_SCHOLAR_DOC', `Deleted document '${docKey}' from scholar ${p.name} (${p.regNo})`);
    if (window.appController) {
      window.appController.showToast('Document deleted successfully.', 'success');
      window.appController.navigateTo('phd_profile_detail');
    }
  } catch (err) {
    if (window.appController) window.appController.showToast(`Delete failed: ${err.message}`, 'danger');
  }
};

window.deleteCustomVaultDoc = async function(idx, sourceType = 'vaultFiles', docId = '') {
  if (!Auth.hasPermission('phd.docs.delete')) {
    if (window.appController) window.appController.showToast('Access Denied: You do not have permission to delete PhD documents.', 'danger');
    return;
  }
  if (!confirm('Are you sure you want to delete this archived document?')) return;
  try {
    const regNo = window.appController ? window.appController.selectedPhdRegNo : null;
    if (!regNo) return;
    const p = await VaultDB.get('students', regNo);
    if (!p) return;

    if (sourceType === 'customDocument') {
      if (p.vault && p.vault.customDocument) {
        const targetName = p.vault.customDocument.name;
        delete p.vault.customDocument;
        if (Array.isArray(p.vaultFiles)) {
          p.vaultFiles = p.vaultFiles.filter(d => d.name !== targetName);
        }
      }
    } else if (sourceType === 'documents') {
      if (Array.isArray(p.documents)) {
        p.documents = p.documents.filter(d => String(d.docId) !== String(docId));
      }
    } else {
      let removed = null;
      if (Array.isArray(p.vaultFiles) && idx >= 0 && idx < p.vaultFiles.length) {
        removed = p.vaultFiles.splice(idx, 1)[0];
      }
      if (p.vault && p.vault.customDocument) {
        if (!p.vaultFiles || p.vaultFiles.length === 0 || (removed && p.vault.customDocument.name === removed.name)) {
          delete p.vault.customDocument;
        }
      }
    }

    await VaultDB.put('students', p);
    if (window.appController) {
      window.appController.showToast('Archived document removed.', 'success');
      window.appController.navigateTo('phd_profile_detail');
    }
  } catch (e) {
    if (window.appController) window.appController.showToast(`Delete failed: ${e.message}`, 'danger');
  }
};

// 4b. Direct Slot Upload Modal for PhD Life-Cycle Categories
window.openDirectSlotUploadModal = async function(regNo, slotKey) {
  if (!Auth.hasPermission('phd.docs.upload')) {
    if (window.appController) window.appController.showToast('Access Denied: You do not have permission to upload PhD documents.', 'danger');
    return;
  }
  try {
    const p = await VaultDB.get('students', regNo);
    if (!p) {
      if (window.appController) window.appController.showToast('Scholar profile not found.', 'danger');
      return;
    }
    const slotDef = DOCUMENT_SLOT_DEFINITIONS.find(d => d.key === slotKey);
    const slotLabel = slotDef ? slotDef.label : (slotKey === 'guideLetter' ? 'Research Supervisor & Committee Allocation Letter' : slotKey);
    const session = Auth.getCurrentSession();

    const bodyHtml = `
      <div class="flex-column gap-3 animate-fade-in" style="font-size: 0.95rem;">
        <div style="background: linear-gradient(135deg, rgba(46, 211, 183, 0.12), rgba(26, 186, 255, 0.12)); border: 1px solid rgba(46, 211, 183, 0.35); border-radius: var(--radius-sm); padding: 0.85rem 1rem;">
          <div style="font-weight: 700; color: var(--primary); font-size: 1rem;">
            <i class="fas fa-arrow-up-from-bracket"></i> Upload Document: ${slotLabel}
          </div>
          <div class="text-muted" style="font-size: 0.83rem; margin-top: 0.25rem;">
            Candidate: <strong>${p.name}</strong> (${p.regNo}) &bull; Target Category: <strong>${slotLabel}</strong>
          </div>
        </div>

        <div id="direct-slot-dropzone" style="border: 2px dashed var(--primary); border-radius: var(--radius-md); padding: 2rem 1.5rem; text-align: center; background: rgba(46, 211, 183, 0.03); cursor: pointer; transition: all 0.2s ease;">
          <i class="fas fa-file-arrow-up" style="font-size: 2.8rem; color: var(--primary); margin-bottom: 0.5rem;"></i>
          <div style="font-weight: 700; font-size: 1.05rem; color: var(--text);">Drop ${slotLabel} Here</div>
          <div class="text-muted" style="font-size: 0.82rem; margin-top: 0.25rem;">Supports PDF documents and scanned images (PNG, JPG)</div>
          <button type="button" class="btn btn-primary btn-sm" style="margin-top: 1rem;" onclick="document.getElementById('direct-slot-file-input').click()">
            <i class="fas fa-folder-open"></i> Select File
          </button>
          <input type="file" id="direct-slot-file-input" class="d-none" accept="application/pdf,image/*">
        </div>

        <div id="direct-slot-file-details" class="d-none" style="padding: 0.85rem 1rem; background: var(--surface); border: 1px solid var(--border); border-radius: var(--radius-sm);">
          <div class="flex justify-between align-center">
            <div class="flex align-center gap-2" style="overflow: hidden;">
              <i class="fas fa-file-pdf text-danger" style="font-size: 1.5rem;"></i>
              <div style="overflow: hidden;">
                <div id="direct-slot-filename" style="font-weight: 700; font-size: 0.92rem; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">file.pdf</div>
                <div id="direct-slot-filesize" class="text-muted" style="font-size: 0.78rem;">0 KB</div>
              </div>
            </div>
            <button type="button" class="btn btn-secondary btn-sm" id="direct-slot-remove-file">
              <i class="fas fa-times text-danger"></i>
            </button>
          </div>
        </div>

        <div id="direct-slot-scan-status" class="d-none" style="font-size: 0.83rem; color: var(--primary); padding: 0.5rem 0.75rem; background: var(--background); border-radius: var(--radius-xs);">
          <i class="fas fa-spinner fa-spin"></i> Reading and verifying document content...
        </div>

        <div class="flex justify-end gap-2" style="margin-top: 0.75rem; border-top: 1px solid var(--border); padding-top: 1rem;">
          <button type="button" class="btn btn-secondary" id="direct-slot-cancel-btn">Cancel</button>
          <button type="button" class="btn btn-primary" id="direct-slot-submit-btn" disabled>
            <i class="fas fa-check-circle"></i> Save to Vault & Update Dossier
          </button>
        </div>
      </div>
    `;

    UI.openModal(`Upload Document: ${slotLabel}`, bodyHtml);

    let chosenFile = null;
    let chosenBase64 = null;
    let extractedFields = {};

    const dropzone = document.getElementById('direct-slot-dropzone');
    const fileInput = document.getElementById('direct-slot-file-input');
    const detailsEl = document.getElementById('direct-slot-file-details');
    const filenameEl = document.getElementById('direct-slot-filename');
    const filesizeEl = document.getElementById('direct-slot-filesize');
    const submitBtn = document.getElementById('direct-slot-submit-btn');
    const removeBtn = document.getElementById('direct-slot-remove-file');
    const scanStatus = document.getElementById('direct-slot-scan-status');

    document.getElementById('direct-slot-cancel-btn').onclick = UI.closeModal;

    const onFileSelected = async (file) => {
      if (!file) return;
      chosenFile = file;
      filenameEl.innerText = file.name;
      filesizeEl.innerText = `${(file.size / 1024).toFixed(1)} KB`;
      detailsEl.classList.remove('d-none');
      dropzone.classList.add('d-none');
      submitBtn.disabled = true;
      scanStatus.classList.remove('d-none');

      try {
        chosenBase64 = await readFileAsBase64(file);
        // Extract text and analyze fields for this slot
        const text = await extractTextFromFile(chosenBase64);
        if (text && text.trim().length >= 10) {
          extractedFields = SmartDocumentClassifier.extractAllFields(text, p.name);
        }
      } catch (err) {
        console.warn('Text scan note for direct upload:', err);
      } finally {
        scanStatus.classList.add('d-none');
        submitBtn.disabled = false;
      }
    };

    dropzone.ondragover = (e) => { e.preventDefault(); dropzone.style.background = 'rgba(46, 211, 183, 0.1)'; };
    dropzone.ondragleave = (e) => { e.preventDefault(); dropzone.style.background = 'rgba(46, 211, 183, 0.03)'; };
    dropzone.ondrop = (e) => {
      e.preventDefault();
      dropzone.style.background = 'rgba(46, 211, 183, 0.03)';
      if (e.dataTransfer.files && e.dataTransfer.files[0]) {
        onFileSelected(e.dataTransfer.files[0]);
      }
    };

    fileInput.onchange = (e) => {
      if (e.target.files && e.target.files[0]) {
        onFileSelected(e.target.files[0]);
      }
    };

    removeBtn.onclick = () => {
      chosenFile = null;
      chosenBase64 = null;
      extractedFields = {};
      fileInput.value = '';
      detailsEl.classList.add('d-none');
      dropzone.classList.remove('d-none');
      submitBtn.disabled = true;
    };

    submitBtn.onclick = async () => {
      if (!chosenBase64) return;
      try {
        submitBtn.disabled = true;
        submitBtn.innerHTML = `<i class="fas fa-spinner fa-spin"></i> Saving...`;

        await VaultDB.commitDocumentIngestion(regNo, {
          fileName: chosenFile ? chosenFile.name : `Document_${slotKey}.pdf`,
          fileBase64: chosenBase64,
          slotKey: slotKey,
          extractedData: extractedFields
        }, extractedFields, session);

        if (window.appController) {
          window.appController.showToast(`Document uploaded successfully and saved to ${p.name}'s Vault.`, 'success');
          UI.closeModal();
          window.appController.navigateTo('phd_profile_detail');
        }
      } catch (err) {
        if (window.appController) window.appController.showToast(`Upload failed: ${err.message}`, 'danger');
        submitBtn.disabled = false;
        submitBtn.innerHTML = `<i class="fas fa-check-circle"></i> Save to Vault & Update Dossier`;
      }
    };

  } catch (err) {
    if (window.appController) window.appController.showToast(`Could not open upload modal: ${err.message}`, 'danger');
  }
};

window.quickToggleSemesterStatus = async function(semester, newStatus) {
  try {
    const regNo = window.appController ? window.appController.selectedPhdRegNo : null;
    if (!regNo) return;
    const p = await VaultDB.get('students', regNo);
    if (!p) return;

    if (!Array.isArray(p.progressReports)) p.progressReports = [];
    if (!Array.isArray(p.modifications)) p.modifications = [];

    let pr = p.progressReports.find(r => String(r.semester) === String(semester));
    if (pr) {
      pr.status = newStatus;
      if (newStatus === 'Submitted' && (!pr.submissionDate || pr.submissionDate === '-')) {
        pr.submissionDate = new Date().toISOString().split('T')[0];
      }
    } else {
      p.progressReports.push({
        id: p.progressReports.length + 1,
        semester: String(semester),
        status: newStatus,
        submissionDate: newStatus === 'Submitted' ? new Date().toISOString().split('T')[0] : '-',
        remarks: `Marked as ${newStatus} manually`,
        file: null
      });
    }

    const session = Auth.getCurrentSession();
    p.modifications.unshift({
      date: new Date().toISOString().split('T')[0],
      timestamp: new Date().toISOString(),
      type: 'PROGRESS_STATUS_TOGGLED',
      description: `Semester ${semester} Progress Report status changed to '${newStatus}'.`,
      modifiedBy: session.name || session.username || 'Admin'
    });

    await VaultDB.put('students', p);
    await VaultDB.addLog(session.username, session.name, 'PROGRESS_STATUS_TOGGLE', `Toggled Sem ${semester} status to ${newStatus} for ${p.name}`);
    if (window.appController) {
      window.appController.showToast(`Semester ${semester} marked as ${newStatus}.`, 'success');
      window.appController.navigateTo('phd_profile_detail');
    }
  } catch (err) {
    if (window.appController) window.appController.showToast(`Update failed: ${err.message}`, 'danger');
  }
};

window.deleteSemesterProgressDoc = async function(semester) {
  if (!Auth.hasPermission('phd.docs.delete')) {
    if (window.appController) window.appController.showToast('Access Denied: You do not have permission to delete PhD documents.', 'danger');
    return;
  }
  if (!confirm(`Are you sure you want to delete the uploaded report file for Semester ${semester}?`)) return;
  try {
    const regNo = window.appController ? window.appController.selectedPhdRegNo : null;
    if (!regNo) return;
    const p = await VaultDB.get('students', regNo);
    if (!p) return;

    if (Array.isArray(p.progressReports)) {
      const pr = p.progressReports.find(r => String(r.semester) === String(semester));
      if (pr) pr.file = null;
    }

    if (!Array.isArray(p.modifications)) p.modifications = [];
    const session = Auth.getCurrentSession();
    p.modifications.unshift({
      date: new Date().toISOString().split('T')[0],
      timestamp: new Date().toISOString(),
      type: 'PROGRESS_FILE_DELETED',
      description: `Deleted document file for Semester ${semester} progress report.`,
      modifiedBy: session.name || session.username || 'Admin'
    });

    await VaultDB.put('students', p);
    if (window.appController) {
      window.appController.showToast(`Semester ${semester} file deleted.`, 'success');
      window.appController.navigateTo('phd_profile_detail');
    }
  } catch (err) {
    if (window.appController) window.appController.showToast(`Delete failed: ${err.message}`, 'danger');
  }
};

window.deleteArchivedCommitteeDoc = async function(histIdx) {
  if (!Auth.hasPermission('phd.docs.delete')) {
    if (window.appController) window.appController.showToast('Access Denied: You do not have permission to delete PhD documents.', 'danger');
    return;
  }
  if (!confirm('Are you sure you want to delete this previous committee order document?')) return;
  try {
    const regNo = window.appController ? window.appController.selectedPhdRegNo : null;
    if (!regNo) return;
    const p = await VaultDB.get('students', regNo);
    if (!p || !Array.isArray(p.committeeHistory) || !p.committeeHistory[histIdx]) return;

    p.committeeHistory[histIdx].fileBase64 = null;
    p.committeeHistory[histIdx].fileName = null;

    if (!Array.isArray(p.modifications)) p.modifications = [];
    const session = Auth.getCurrentSession();
    p.modifications.unshift({
      date: new Date().toISOString().split('T')[0],
      timestamp: new Date().toISOString(),
      type: 'COMMITTEE_DOC_DELETED',
      description: `Deleted archived committee order document for order ${p.committeeHistory[histIdx].orderNumber || ''}.`,
      modifiedBy: session.name || session.username || 'Admin'
    });

    await VaultDB.put('students', p);
    if (window.appController) {
      window.appController.showToast('Previous committee order file deleted.', 'success');
      window.appController.navigateTo('phd_profile_detail');
    }
  } catch (err) {
    if (window.appController) window.appController.showToast(`Delete failed: ${err.message}`, 'danger');
  }
};

// --- AI Auto-Extraction Logic ---

async function extractPDFText(base64Data) {
  let fullText = '';
  try {
    if (typeof pdfjsLib === 'undefined') {
      try {
        await loadScript('js/vendor/pdf.min.js');
      } catch (localErr) {
        console.warn('Local pdf.js unavailable, loading from CDN:', localErr);
        await loadScript('https://cdnjs.cloudflare.com/ajax/libs/pdf.js/3.11.174/pdf.min.js');
      }
    }
    try {
      if (typeof pdfjsLib !== 'undefined' && pdfjsLib.GlobalWorkerOptions && !pdfjsLib.GlobalWorkerOptions.workerSrc) {
        pdfjsLib.GlobalWorkerOptions.workerSrc = 'js/vendor/pdf.worker.min.js';
      }
    } catch (wErr) {
      console.warn('Worker config note:', wErr);
    }
    const base64Part = base64Data.startsWith('data:') ? base64Data.split(',')[1] : base64Data;
    const binary = atob(base64Part);
    const bytes = new Uint8Array(binary.length);
    for (let i = 0; i < binary.length; i++) {
      bytes[i] = binary.charCodeAt(i);
    }
    const loadingTask = pdfjsLib.getDocument({ data: bytes });
    const pdf = await loadingTask.promise;
    for (let i = 1; i <= pdf.numPages; i++) {
      const page = await pdf.getPage(i);
      const content = await page.getTextContent();
      if (content.items && content.items.length > 0) {
        // Group items vertically by Y position to preserve document lines and table rows
        const lineTolerance = 4;
        const sorted = [...content.items].sort((a, b) => {
          const yA = a.transform ? a.transform[5] : 0;
          const yB = b.transform ? b.transform[5] : 0;
          if (Math.abs(yA - yB) > lineTolerance) {
            return yB - yA; // top to bottom
          }
          const xA = a.transform ? a.transform[4] : 0;
          const xB = b.transform ? b.transform[4] : 0;
          return xA - xB; // left to right
        });

        const lines = [];
        let curLine = [];
        let curY = null;

        for (const itm of sorted) {
          if (!itm.str && !itm.hasEOL) continue;
          const y = itm.transform ? itm.transform[5] : 0;
          if (curY === null || Math.abs(y - curY) > lineTolerance) {
            if (curLine.length > 0) {
              lines.push(curLine.join(' ').trim());
            }
            curLine = [itm.str];
            curY = y;
          } else {
            curLine.push(itm.str);
          }
        }
        if (curLine.length > 0) {
          lines.push(curLine.join(' ').trim());
        }

        fullText += lines.join('\n') + '\n';
      }
    }

  } catch (err) {
    console.warn('PDF.js text extraction failed or library unavailable, falling back to raw stream parser:', err);
  }

  // If text layer has almost no content (e.g. non-standard font encoding or compressed streams), run offline raw stream parser
  if (!fullText || fullText.trim().length < 25) {
    const raw = extractRawPDFStreamText(base64Data);
    if (raw && raw.trim().length >= 10) {
      fullText = raw;
    }
  }

  return fullText;
}

export function extractRawPDFStreamText(base64Data) {
  try {
    const base64Part = base64Data.startsWith('data:') ? base64Data.split(',')[1] : base64Data;
    const binary = atob(base64Part);
    const textChunks = [];
    const tjRegex = /\(([^)]+)\)\s*Tj/g;
    let m;
    while ((m = tjRegex.exec(binary)) !== null) {
      textChunks.push(m[1]);
    }
    const arrayTjRegex = /\[(.*?)\]\s*TJ/g;
    while ((m = arrayTjRegex.exec(binary)) !== null) {
      const inner = m[1];
      const innerMatches = inner.matchAll(/\(([^)]+)\)/g);
      for (const im of innerMatches) {
        textChunks.push(im[1]);
      }
    }
    const wordMatches = binary.match(/[A-Za-z0-9][A-Za-z0-9\s.,/\-_:;()]{4,}/g);
    if (wordMatches) {
      for (const w of wordMatches) {
        if (!/^(Filter|FlateDecode|Length|Type|ObjStm|Subtype|MediaBox|FontFile|Encoding|ToUnicode|XObject|Catalog|Pages|Root)/i.test(w)) {
          textChunks.push(w);
        }
      }
    }
    return textChunks.join(' ').trim();
  } catch (fallbackErr) {
    console.warn('Fallback PDF parser failed:', fallbackErr);
    return '';
  }
}

async function extractImageText(base64Data) {
  // If Tesseract is not available or offline, return empty text gracefully without throwing or fetching from CDN
  if (typeof Tesseract === 'undefined' || !navigator.onLine) {
    return '';
  }
  try {
    const ocrPromise = (async () => {
      try {
        const result = await Tesseract.recognize(base64Data, 'eng');
        return (result && result.data && result.data.text) ? result.data.text : '';
      } catch (e) {
        return '';
      }
    })();
    const timeoutPromise = new Promise(resolve => setTimeout(() => resolve(''), 2500));
    return await Promise.race([ocrPromise, timeoutPromise]);
  } catch (err) {
    console.warn('Image OCR skipped or failed:', err);
    return '';
  }
}

async function extractTextFromFile(base64Data) {
  if (base64Data.startsWith('data:application/pdf') || base64Data.startsWith('JVBERi')) {
    return await extractPDFText(base64Data);
  } else if (base64Data.startsWith('data:image/') || base64Data.startsWith('iVBORw0KGgo') || base64Data.startsWith('/9j/')) {
    let imgData = base64Data;
    if (!base64Data.startsWith('data:')) {
      imgData = 'data:image/png;base64,' + base64Data;
    }
    return await extractImageText(imgData);
  }
  return '';
}

function parseTextWithRegex(text, scholarName = '') {
  return SmartDocumentClassifier.extractAllFields(text, scholarName);
}


async function callGeminiAI(text, apiKey) {
  const url = `https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=${apiKey}`;
  const prompt = `You are an expert academic document parsing AI for a university research portal (YSAICDS Vault).
You must analyze the document text and extract all available academic, committee, and milestone information.

CRITICAL INSTRUCTIONS:
1. MULTILINGUAL & MULTI-FORMAT SUPPORT: The document may be written in English, Hindi (Devanagari script), bilingual English/Hindi, or transliterated Hindi. It may be structured as a formal letter, an official notification/order, an administrative memorandum, a multi-column table, a bulleted list, a progress report, a marks sheet, or narrative paragraphs.
2. SCHOLAR vs FACULTY: Accurately distinguish the PhD Scholar (candidate/student) from the faculty members (Supervisor, Co-Supervisor, Committee Chairperson, Committee Members, External Experts). Never extract the candidate's name as a faculty member or supervisor.
3. ACCURATE COMMITTEE MEMBERS ONLY:
   - Identify ONLY the actual, current, active committee members as explicitly stated in the letter or table.
   - DO NOT assume, invent, or create any External Expert or Co-Supervisor if not explicitly designated as such in the text!
   - If no External Expert is specified in the letter, 'racExternal' MUST be empty string "".
   - If no Co-Supervisor is specified in the letter, 'coSupervisor' MUST be empty string "".
   - HISTORICAL / REPLACED MEMBERS: If the document notes that certain members were replaced (e.g. 'Dr. X is replaced with Dr. Y'), do NOT include the replaced faculty (Dr. X) as current members! Only include the current active members (Dr. Y).
   - NO INCOMPLETE SENTENCES: Ensure every extracted name is strictly a person's name with their title (e.g. 'Prof. Pankaj Vaidya', 'Dr. Gaurav Gupta'). Never return sentence fragments, administrative words, or verbs.
4. EXTRACT ALL PERTINENT FIELDS: Normalize dates to ISO format (YYYY-MM-DD). If a field is not present, return an empty string "".
5. Return ONLY a valid JSON object matching the JSON schema below. No markdown fences, no explanatory text.

JSON Schema:
{
  "scholarName": "Full name of PhD Scholar/Candidate without prefixes like Mr./Ms./डॉ./श्री",
  "regNo": "Registration number / Roll number / Enrollment number (e.g. DF202563096, PHD2024001)",
  "specialization": "Branch / Specialization / Research Area / Programme (e.g. PhD Computer Science & Engineering (CSE))",
  "department": "Department or School name (e.g. Yogananda School of AI, Computer and Data Sciences)",
  "orderNumber": "Official notification or order reference number (e.g. SU/YSAICDS/25/120)",
  "guideAllocationDate": "Guide allocation date or committee constitution order date in YYYY-MM-DD",
  "researchTopic": "Research topic, proposed thesis title, or synopsis proposal title",
  "admissionDate": "Admission Date in YYYY-MM-DD",
  "supervisor": "Primary Research Supervisor / Convener name with academic title (e.g. Prof. Pankaj Vaidya)",
  "coSupervisor": "Co-Supervisor name with academic title strictly if explicitly stated, else empty string",
  "racSupervisor": "RGC Supervisor / Convener name",
  "racChairman": "Committee Chairperson / Head of School if specified",
  "racMember1": "First regular RGC committee member name",
  "racMember2": "Second regular RGC committee member name",
  "racMember3": "Third regular RGC committee member name if present",
  "racMember4": "Fourth regular RGC committee member name if present",
  "racMember5": "Fifth regular RGC committee member name if present",
  "racExternal": "External Subject Expert name strictly if explicitly stated as external, else empty string",
  "rgcRevisionNote": "Summary of any committee revisions mentioned (e.g. Dr. Ravi Kant replaced Dr. Sriti Thakur)",
  "courseworkCompletionDate": "Coursework completion date in YYYY-MM-DD",
  "comprehensiveExamDate": "Comprehensive exam / viva date in YYYY-MM-DD",
  "synopsisSubmissionDate": "Synopsis submission date in YYYY-MM-DD",
  "synopsisPresentationDate": "Synopsis defense / presentation date in YYYY-MM-DD",
  "synopsisApprovalDate": "Synopsis approval date in YYYY-MM-DD",
  "preThesisDate": "Pre-thesis presentation / defense / colloquium date in YYYY-MM-DD",
  "preThesisSubmissionDate": "Pre-thesis submission date in YYYY-MM-DD",
  "preThesisApprovalDate": "Pre-thesis approval date in YYYY-MM-DD",
  "thesisSubmissionDate": "Final thesis submission date in YYYY-MM-DD",
  "vivaDate": "Final oral defense / viva-voce date in YYYY-MM-DD",
  "degreeAwardDate": "Degree award or provisional notification date in YYYY-MM-DD",
  "plagiarismPercent": "Similarity / Plagiarism percentage with % sign (e.g. 7%)",
  "marksSGPA": "SGPA / SPI if coursework marks card",
  "marksCGPA": "CGPA / CPI if coursework marks card",
  "semester": "Semester number (1-10) if progress report or marks card",
  "progressRemarks": "Progress report summary or remarks if progress document",
  "progressDate": "Progress report submission date in YYYY-MM-DD",
  "nocNumber": "NOC reference number if NOC certificate",
  "status": "Scholar status: 'active', 'dropout', 'rusticated', or 'completed' if mentioned",
  "exitYear": "Exit year if discontinued/withdrawn",
  "documentSlot": "Best matching vault slot key: racCommitteeOrder, guideLetter, synopsisNotice, synopsisSubmission, synopsisApproval, preThesisNotice, preThesisSubmission, preThesisApproval, finalThesisNotice, finalThesisSubmission, finalThesisApproval, plagiarismReport, progressReport, marksRecord, noDues, feeReceipt, discontinuationNotice, or customDocument"
}

Document Text:
${text}`;

  const payload = {
    contents: [{
      parts: [{ text: prompt }]
    }],
    generationConfig: {
      responseMimeType: "application/json"
    }
  };

  const response = await fetch(url, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload)
  });

  if (!response.ok) {
    throw new Error(`Gemini API error: ${response.statusText}`);
  }

  const json = await response.json();
  const rawText = json.candidates[0].content.parts[0].text;
  return JSON.parse(rawText.trim());
}

// --- Smart PhD Document Ingestion Pipeline ---
window.triggerSmartPhdDocumentIngest = async function(base64Data, fileName, preferredRegNo, appController) {
  try {
    appController.showToast('Smart Ingest: Scanning and analyzing document contents...', 'info');
    let text = '';
    try {
      text = await Promise.race([
        extractTextFromFile(base64Data),
        new Promise((_, reject) => setTimeout(() => reject(new Error('Extraction timeout')), 4000))
      ]);
    } catch (e) {
      console.warn('Smart Ingest text extraction note:', e);
    }

    const allStudents = await VaultDB.getAll('students');
    const isPhdScholar = s => s && (String(s.type || '').toUpperCase() === 'PHD' || String(s.courseName || s.specialization || s.program || '').toUpperCase().includes('PHD'));
    const phdStudents = allStudents.filter(isPhdScholar);
    if (phdStudents.length === 0) {
      appController.showToast('No PhD Scholars found in records to match against.', 'warning');
      return;
    }

    const session = Auth.getCurrentSession();
    const approxSize = base64Data ? Math.round(base64Data.length * 0.75) : 0;

    // 1. Unified Deep Document Analysis (Primary RegNo identification, classification, revision, duplicate, information mapping)
    let analyzed = await SmartDocumentClassifier.analyzeDocument(
      { name: fileName, size: approxSize },
      base64Data,
      text,
      phdStudents,
      preferredRegNo
    );

    // Optional Gemini enhancement if API key present
    const apiKey = localStorage.getItem('gemini_api_key');
    if (apiKey) {
      try {
        const aiExtracted = await callGeminiAI(text, apiKey);
        if (aiExtracted && typeof aiExtracted === 'object') {
          Object.assign(analyzed.extractedData, aiExtracted);
          analyzed.fieldMappings = SmartDocumentClassifier.computeFieldMappings(analyzed.extractedData, analyzed.student);
        }
      } catch (err) {
        console.warn('Gemini enhancement skipped:', err);
      }
    }

    let currentStudent = analyzed.student || (preferredRegNo ? phdStudents.find(s => s.regNo === preferredRegNo) : null) || phdStudents[0];
    let currentSlotKey = analyzed.slotKey || 'customDocument';

    // Build scholar dropdown options
    const renderScholarOptions = (selectedReg) => {
      return phdStudents.map(s => `
        <option value="${s.regNo}" ${selectedReg === s.regNo ? 'selected' : ''}>
          ${s.name} (${s.regNo}) - ${s.courseName || s.specialization || 'PhD'}
        </option>
      `).join('');
    };

    // Build vault slot options
    const renderSlotOptions = (selectedKey) => {
      return DOCUMENT_SLOT_DEFINITIONS.map(def => `
        <option value="${def.key}" ${selectedKey === def.key ? 'selected' : ''}>
          ${def.label}
        </option>
      `).join('');
    };

    // Build mapping table HTML
    const renderMappingsTableHtml = (mappings) => {
      if (!mappings || mappings.length === 0) {
        return `
          <div style="padding: 1.25rem; background: var(--background); border-radius: var(--radius-sm); border: 1px dashed var(--border); text-align: center; color: var(--text-muted); font-size: 0.85rem;">
            <i class="fas fa-circle-info" style="font-size: 1.25rem; margin-bottom: 0.35rem; display: block; color: var(--primary);"></i>
            No new profile attributes detected in text. The original document will still be archived in the scholar's Vault folder.
          </div>
        `;
      }

      return `
        <div class="table-container" style="max-height: 280px; overflow-y: auto; border: 1px solid var(--border); border-radius: var(--radius-sm);">
          <table class="data-table" style="font-size: 0.85rem; margin-bottom: 0;">
            <thead>
              <tr style="position: sticky; top: 0; background: var(--surface); z-index: 2;">
                <th style="min-width: 140px;">Attribute</th>
                <th style="min-width: 160px;">Extracted Value</th>
                <th style="min-width: 130px;">Current Profile Value</th>
                <th style="min-width: 220px;">Destination in PhD Module</th>
                <th class="text-center" style="width: 70px;">Apply</th>
              </tr>
            </thead>
            <tbody id="smart-mappings-tbody">
              ${mappings.map(m => `
                <tr style="${m.willChange ? 'background-color: rgba(46, 211, 183, 0.05);' : ''}">
                  <td>
                    <strong>${m.label}</strong>
                    <div class="text-muted" style="font-size: 0.74rem;">${m.section}</div>
                  </td>
                  <td class="font-bold text-primary" style="word-break: break-word;">${m.extracted}</td>
                  <td class="text-muted" style="word-break: break-word;">${m.current || '(Empty)'}</td>
                  <td>
                    <span class="badge badge-secondary" style="font-weight: 600; font-size: 0.76rem;">
                      <i class="fas fa-folder-open"></i> ${m.tabLabel}
                    </span>
                    <div style="font-size: 0.75rem; color: var(--text-muted); margin-top: 2px;">
                      ${m.displayLocation}
                    </div>
                  </td>
                  <td class="text-center">
                    <input type="checkbox" class="smart-apply-field-checkbox" data-key="${m.key}" data-val="${String(m.extracted).replace(/"/g, '&quot;')}" ${m.apply ? 'checked' : ''} style="transform: scale(1.2); cursor: pointer;">
                  </td>
                </tr>
              `).join('')}
            </tbody>
          </table>
        </div>
      `;
    };

    const getMatchedBadge = () => {
      if (analyzed.regNoMatched || (analyzed.matchMethod && analyzed.matchMethod.includes('Registration Number'))) {
        return `<span class="badge badge-success"><i class="fas fa-id-card"></i> RegNo: ${analyzed.selectedRegNo} (${analyzed.matchMethod})</span>`;
      } else if (analyzed.matchedStudent) {
        return `<span class="badge badge-info"><i class="fas fa-user-check"></i> ${analyzed.matchMethod}</span>`;
      } else {
        return `<span class="badge badge-danger"><i class="fas fa-triangle-exclamation"></i> Action Required: Select Scholar</span>`;
      }
    };

    const modalBodyHtml = `
      <div class="flex-column gap-3 animate-fade-in" style="font-size: 0.9rem;">
        <!-- Header Banner -->
        <div style="background: linear-gradient(135deg, rgba(46, 211, 183, 0.1), rgba(26, 186, 255, 0.1)); border: 1px solid rgba(46, 211, 183, 0.3); padding: 1rem 1.25rem; border-radius: var(--radius-md);">
          <div class="flex align-center justify-between flex-wrap gap-2">
            <div>
              <div style="font-weight: 700; color: var(--primary); font-size: 1.05rem;">
                <i class="fas fa-wand-magic-sparkles"></i> Document Read & Analyzed Successfully
              </div>
              <div class="text-muted" style="font-size: 0.84rem; margin-top: 0.25rem;">
                File: <strong>${fileName}</strong> &bull; Size: ${(approxSize / 1024).toFixed(1)} KB
              </div>
            </div>
            <div class="flex align-center gap-2 flex-wrap">
              ${getMatchedBadge()}
              <span class="badge ${analyzed.confidence === 'high' ? 'badge-success' : 'badge-warning'}">
                Confidence: ${(analyzed.confidence || 'MEDIUM').toUpperCase()}
              </span>
            </div>
          </div>
        </div>

        ${analyzed.isRevision ? `
          <div style="padding: 0.75rem 1rem; background: rgba(59, 130, 246, 0.08); border-left: 4px solid #3b82f6; border-radius: var(--radius-sm); font-size: 0.85rem; color: var(--text);">
            <div style="font-weight: 700; color: #2563eb;"><i class="fas fa-code-branch"></i> Revision / Reconstitution Notice Detected</div>
            <div style="margin-top: 0.2rem;">${analyzed.revisionReason} The previous active committee details will be safely preserved in the scholar's <strong>Revision History</strong>.</div>
          </div>
        ` : ''}

        ${analyzed.isDuplicate ? `
          <div style="padding: 0.75rem 1rem; background: rgba(245, 158, 11, 0.08); border-left: 4px solid #f59e0b; border-radius: var(--radius-sm); font-size: 0.85rem; color: var(--text);">
            <div style="font-weight: 700; color: #b45309;"><i class="fas fa-clone"></i> Duplicate Document Notice</div>
            <div style="margin-top: 0.2rem;">${analyzed.duplicateReason}</div>
          </div>
        ` : ''}

        <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(280px, 1fr)); gap: 1rem;">
          <div class="form-group" style="margin-bottom: 0;">
            <label class="form-label" style="font-weight: 700;">
              Identified PhD Scholar <span class="text-danger">*</span>
            </label>
            <select id="smart-ingest-scholar-select" class="form-control" style="padding-left: 0.85rem;">
              ${renderScholarOptions(currentStudent ? currentStudent.regNo : '')}
            </select>
          </div>

          <div class="form-group" style="margin-bottom: 0;">
            <label class="form-label" style="font-weight: 700;">
              Target Document Category & Vault Folder <span class="text-danger">*</span>
            </label>
            <select id="smart-ingest-slot-select" class="form-control" style="padding-left: 0.85rem;">
              ${renderSlotOptions(currentSlotKey)}
            </select>
          </div>
        </div>

        <div style="margin-top: 0.5rem;">
          <div class="flex justify-between align-center" style="margin-bottom: 0.5rem;">
            <h5 style="color: var(--primary); margin: 0; display: flex; align-items: center; gap: 0.5rem; font-size: 0.95rem;">
              <i class="fas fa-diagram-project"></i> Automatic Information Mapping & Destination Sync
              <span class="badge badge-info" id="smart-mappings-count" style="font-size: 0.78rem;">${analyzed.fieldMappings.length} attributes</span>
            </h5>
            <small class="text-muted">Uncheck any attribute you do not wish to update</small>
          </div>
          <div id="smart-mappings-container">
            ${renderMappingsTableHtml(analyzed.fieldMappings)}
          </div>
        </div>

        <div class="flex justify-between align-center flex-wrap gap-2" style="margin-top: 1rem; border-top: 1px solid var(--border); padding-top: 1rem;">
          <div class="text-muted" style="font-size: 0.82rem;">
            <i class="fas fa-shield-check text-success"></i> Vault archives original file. Profile and audit trail update automatically.
          </div>
          <div class="flex gap-2">
            <button id="smart-ingest-cancel-btn" class="btn btn-secondary">Cancel</button>
            <button id="smart-ingest-confirm-btn" class="btn btn-primary">
              <i class="fas fa-check-circle"></i> Save to Vault & Update Profile
            </button>
          </div>
        </div>
      </div>
    `;

    UI.openModal('Smart Document Ingest & Profile Sync', modalBodyHtml);

    document.getElementById('smart-ingest-cancel-btn').onclick = () => {
      UI.closeModal();
    };

    // Scholar selection change listener - recompute mappings dynamically
    const scholarSelect = document.getElementById('smart-ingest-scholar-select');
    scholarSelect.onchange = (e) => {
      const reg = e.target.value;
      const newStudent = phdStudents.find(s => s.regNo === reg);
      if (newStudent) {
        currentStudent = newStudent;
        const newMappings = SmartDocumentClassifier.computeFieldMappings(analyzed.extractedData, newStudent);
        analyzed.fieldMappings = newMappings;
        document.getElementById('smart-mappings-container').innerHTML = renderMappingsTableHtml(newMappings);
        const countBadge = document.getElementById('smart-mappings-count');
        if (countBadge) countBadge.innerText = `${newMappings.length} attributes`;
      }
    };

    document.getElementById('smart-ingest-confirm-btn').onclick = async () => {
      const selectedRegNo = document.getElementById('smart-ingest-scholar-select').value;
      const selectedSlot = document.getElementById('smart-ingest-slot-select').value;
      const confirmBtn = document.getElementById('smart-ingest-confirm-btn');

      if (!selectedRegNo) {
        appController.showToast('Please select a PhD Scholar.', 'warning');
        return;
      }

      confirmBtn.disabled = true;
      confirmBtn.innerHTML = `<i class="fas fa-spinner fa-spin"></i> Saving...`;

      // Gather checked field updates
      const fieldUpdates = {};
      document.querySelectorAll('.smart-apply-field-checkbox:checked').forEach(cb => {
        const key = cb.getAttribute('data-key');
        const val = cb.getAttribute('data-val');
        fieldUpdates[key] = val;
      });

      await VaultDB.commitDocumentIngestion(selectedRegNo, {
        fileName,
        fileBase64: base64Data,
        slotKey: selectedSlot,
        isRevision: analyzed.isRevision,
        revisionReason: analyzed.revisionReason
      }, fieldUpdates, session);

      appController.showToast(`Document saved to Vault and profile updated successfully!`, 'success');
      UI.closeModal();

      // Navigate to candidate dossier with target tab active
      appController.selectedPhdRegNo = selectedRegNo;
      const slotDef = DOCUMENT_SLOT_DEFINITIONS.find(d => d.key === selectedSlot);
      if (slotDef && slotDef.tab) {
        appController.activePhdTab = slotDef.tab;
      } else if (selectedSlot === 'racCommitteeOrder' || selectedSlot === 'revisedCommitteeOrder') {
        appController.activePhdTab = 'rac';
      } else if (selectedSlot === 'progressReport') {
        appController.activePhdTab = 'progress';
      } else {
        appController.activePhdTab = 'vault';
      }
      appController.navigateTo('phd_profile_detail');
    };

  } catch (err) {
    console.error('Smart Document Ingest failed:', err);
    appController.showToast(`Smart Ingest error: ${err.message}`, 'danger');
  }
};

// --- Bulk PhD Document Upload & Smart Ingestion Pipeline ---
window.openBulkPhdDocumentIngestModal = async function(preferredRegNo, appController) {
  try {
    const allStudents = await VaultDB.getAll('students');
    const isPhdScholar = s => s && (String(s.type || '').toUpperCase() === 'PHD' || String(s.courseName || s.specialization || s.program || '').toUpperCase().includes('PHD'));
    const phdStudents = allStudents.filter(isPhdScholar);
    const session = Auth.getCurrentSession();

    if (phdStudents.length === 0) {
      appController.showToast('No PhD Scholars found in records to match against.', 'warning');
      return;
    }

    const modalEl = document.getElementById('app-modal');
    const modalContainer = modalEl ? modalEl.querySelector('.modal-container') : null;
    const origMaxWidth = modalContainer ? modalContainer.style.maxWidth : '';
    const origWidth = modalContainer ? modalContainer.style.width : '';

    if (modalContainer) {
      modalContainer.style.maxWidth = '1180px';
      modalContainer.style.width = '96%';
    }

    const cleanupModalStyles = () => {
      if (modalContainer) {
        modalContainer.style.maxWidth = origMaxWidth;
        modalContainer.style.width = origWidth;
      }
    };

    let selectedFiles = [];
    let analyzedResults = [];

    const renderFileSelectView = () => {
      return `
        <div id="bulk-ingest-wrapper" class="flex-column gap-3 animate-fade-in" style="font-size: 0.95rem;">
          <div style="background: linear-gradient(135deg, rgba(147, 51, 234, 0.08), rgba(79, 70, 229, 0.08)); border: 1px solid rgba(147, 51, 234, 0.25); padding: 1rem 1.25rem; border-radius: var(--radius-md);">
            <div class="flex align-center gap-3">
              <div style="width: 44px; height: 44px; border-radius: 50%; background: #9333ea; color: white; display: flex; align-items: center; justify-content: center; font-size: 1.25rem; flex-shrink: 0;">
                <i class="fas fa-layer-group"></i>
              </div>
              <div>
                <div style="font-weight: 700; color: #9333ea; font-size: 1.05rem;">Bulk PhD Document Upload & Smart Ingestion Pipeline</div>
                <div class="text-muted" style="font-size: 0.85rem; margin-top: 0.2rem;">
                  Upload multiple documents and different document types simultaneously. The system reads and analyzes each document individually, uses <strong>Registration Number as primary identifier</strong>, classifies document types, extracts all information across sections, and safely assigns files to students' dedicated Vaults.
                </div>
              </div>
            </div>
          </div>

          <div id="bulk-dropzone" style="border: 2px dashed #9333ea; border-radius: var(--radius-md); padding: 2.5rem 1.5rem; text-align: center; background: rgba(147, 51, 234, 0.02); cursor: pointer; transition: all 0.2s ease;">
            <i class="fas fa-cloud-arrow-up" style="font-size: 3.2rem; color: #9333ea; margin-bottom: 0.75rem;"></i>
            <div style="font-weight: 700; font-size: 1.15rem; color: var(--text);">Drag & Drop Multiple PhD Documents Here</div>
            <div class="text-muted" style="font-size: 0.85rem; margin-top: 0.35rem;">
              Select multiple PDF documents or scanned images (Orders, Synopsis Notices, Progress Reports, Plagiarism Reports, Marks Cards, Fee Slips, etc.)
            </div>
            <button type="button" class="btn btn-primary btn-sm" style="margin-top: 1.25rem; background: #9333ea; border-color: #9333ea;" onclick="document.getElementById('bulk-files-input').click()">
              <i class="fas fa-folder-open"></i> Browse Multiple Files
            </button>
            <input type="file" id="bulk-files-input" class="d-none" multiple accept="application/pdf,image/*">
          </div>

          <div id="bulk-queue-card" class="d-none" style="background: var(--surface); border: 1px solid var(--border); border-radius: var(--radius-sm); padding: 1rem;">
            <div class="flex justify-between align-center" style="margin-bottom: 0.75rem;">
              <div style="font-weight: 700; font-size: 0.95rem; color: var(--text);">
                <i class="fas fa-list-check text-primary"></i> <span id="bulk-queue-count">0</span> Documents Selected for Processing
              </div>
              <button type="button" class="btn btn-secondary btn-sm" id="bulk-clear-queue-btn">
                <i class="fas fa-trash"></i> Clear All
              </button>
            </div>
            <div id="bulk-queue-list" style="max-height: 200px; overflow-y: auto; display: flex; flex-direction: column; gap: 0.4rem;"></div>
          </div>

          <!-- Progress Block (Hidden initially) -->
          <div id="bulk-progress-block" class="d-none" style="padding: 1.25rem; background: var(--surface); border: 1px solid var(--border); border-radius: var(--radius-sm);">
            <div class="flex justify-between align-center" style="margin-bottom: 0.5rem; font-size: 0.9rem;">
              <strong id="bulk-progress-label" style="color: #9333ea;">Analyzing Documents...</strong>
              <span id="bulk-progress-percent" style="font-weight: 700;">0%</span>
            </div>
            <div style="width: 100%; height: 10px; background: var(--background); border-radius: 5px; overflow: hidden;">
              <div id="bulk-progress-fill" style="width: 0%; height: 100%; background: linear-gradient(90deg, #9333ea, #2ed3b7); transition: width 0.3s ease;"></div>
            </div>
            <div id="bulk-progress-detail" class="text-muted" style="font-size: 0.8rem; margin-top: 0.5rem; font-style: italic;">
              Initializing analysis pipeline...
            </div>
          </div>

          <div class="flex justify-end gap-2" style="border-top: 1px solid var(--border); padding-top: 1rem; margin-top: 0.5rem;">
            <button type="button" class="btn btn-secondary" id="bulk-modal-cancel-btn">Cancel</button>
            <button type="button" class="btn btn-primary" id="bulk-modal-analyze-btn" style="background: #9333ea; border-color: #9333ea;" disabled>
              <i class="fas fa-wand-magic-sparkles"></i> Read & Analyze All Documents (<span id="bulk-btn-count">0</span>)
            </button>
          </div>
        </div>
      `;
    };

    UI.openModal('Bulk PhD Document Upload & Smart Ingestion', renderFileSelectView());

    // Event wires for file selection
    const dropzone = document.getElementById('bulk-dropzone');
    const fileInput = document.getElementById('bulk-files-input');
    const queueCard = document.getElementById('bulk-queue-card');
    const queueCount = document.getElementById('bulk-queue-count');
    const queueList = document.getElementById('bulk-queue-list');
    const analyzeBtn = document.getElementById('bulk-modal-analyze-btn');
    const btnCount = document.getElementById('bulk-btn-count');
    const cancelBtn = document.getElementById('bulk-modal-cancel-btn');
    const clearBtn = document.getElementById('bulk-clear-queue-btn');

    cancelBtn.onclick = () => {
      cleanupModalStyles();
      UI.closeModal();
    };

    const updateQueueUI = () => {
      if (selectedFiles.length === 0) {
        queueCard.classList.add('d-none');
        analyzeBtn.disabled = true;
        btnCount.innerText = '0';
      } else {
        queueCard.classList.remove('d-none');
        analyzeBtn.disabled = false;
        queueCount.innerText = String(selectedFiles.length);
        btnCount.innerText = String(selectedFiles.length);

        queueList.innerHTML = selectedFiles.map((f, i) => `
          <div style="display: flex; justify-content: space-between; align-items: center; padding: 0.4rem 0.6rem; background: var(--background); border-radius: var(--radius-xs); border: 1px solid var(--border); font-size: 0.85rem;">
            <div class="flex align-center gap-2" style="overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">
              <i class="${f.type === 'application/pdf' ? 'fas fa-file-pdf text-danger' : 'fas fa-file-image text-primary'}"></i>
              <strong style="overflow: hidden; text-overflow: ellipsis;">${f.name}</strong>
              <span class="text-muted" style="font-size: 0.78rem;">(${(f.size / 1024).toFixed(1)} KB)</span>
            </div>
            <button type="button" class="btn btn-sm text-danger" onclick="window._bulkRemoveFile(${i})" style="padding: 0.1rem 0.4rem; background: none; border: none; cursor: pointer;">
              <i class="fas fa-times"></i>
            </button>
          </div>
        `).join('');
      }
    };

    window._bulkRemoveFile = (idx) => {
      selectedFiles.splice(idx, 1);
      updateQueueUI();
    };

    clearBtn.onclick = () => {
      selectedFiles = [];
      fileInput.value = '';
      updateQueueUI();
    };

    const handleFiles = (files) => {
      for (let i = 0; i < files.length; i++) {
        const file = files[i];
        if (!selectedFiles.some(f => f.name === file.name && f.size === file.size)) {
          selectedFiles.push(file);
        }
      }
      updateQueueUI();
    };

    dropzone.ondragover = (e) => { e.preventDefault(); dropzone.style.background = 'rgba(147, 51, 234, 0.08)'; };
    dropzone.ondragleave = (e) => { e.preventDefault(); dropzone.style.background = 'rgba(147, 51, 234, 0.02)'; };
    dropzone.ondrop = (e) => {
      e.preventDefault();
      dropzone.style.background = 'rgba(147, 51, 234, 0.02)';
      if (e.dataTransfer.files) handleFiles(e.dataTransfer.files);
    };

    fileInput.onchange = (e) => {
      if (e.target.files) handleFiles(e.target.files);
    };

    // Analyze Action - runs unified SmartDocumentClassifier.analyzeDocument on each file
    analyzeBtn.onclick = async () => {
      if (selectedFiles.length === 0) return;

      dropzone.classList.add('d-none');
      queueCard.classList.add('d-none');
      analyzeBtn.classList.add('d-none');
      cancelBtn.disabled = true;

      const progressBlock = document.getElementById('bulk-progress-block');
      const progressLabel = document.getElementById('bulk-progress-label');
      const progressFill = document.getElementById('bulk-progress-fill');
      const progressPercent = document.getElementById('bulk-progress-percent');
      const progressDetail = document.getElementById('bulk-progress-detail');
      progressBlock.classList.remove('d-none');

      analyzedResults = [];

      for (let i = 0; i < selectedFiles.length; i++) {
        const file = selectedFiles[i];
        const pct = Math.round(((i) / selectedFiles.length) * 100);
        progressPercent.innerText = `${pct}%`;
        progressFill.style.width = `${pct}%`;
        progressLabel.innerText = `Analyzing document ${i + 1} of ${selectedFiles.length}`;
        progressDetail.innerText = `Reading text & matching Registration Number for: ${file.name}...`;

        let base64Data = null;
        let text = '';
        try {
          base64Data = await readFileAsBase64(file);
        } catch (readErr) {
          console.warn(`File read error for ${file.name}:`, readErr);
        }

        if (base64Data) {
          try {
            text = await Promise.race([
              extractTextFromFile(base64Data),
              new Promise((_, reject) => setTimeout(() => reject(new Error('Extraction timed out')), 4000))
            ]);
          } catch (textErr) {
            console.warn(`Text extraction error or timeout for ${file.name}:`, textErr);
          }
        }

        try {
          const analyzed = await Promise.race([
            SmartDocumentClassifier.analyzeDocument(
              file,
              base64Data,
              text,
              phdStudents,
              preferredRegNo
            ),
            new Promise((_, reject) => setTimeout(() => reject(new Error('Analysis timed out')), 4000))
          ]);
          analyzedResults.push(analyzed);
        } catch (analyzeErr) {
          console.warn(`Analysis error or timeout for ${file.name}:`, analyzeErr);
          const fallbackAnalyzed = SmartDocumentClassifier.analyzeDocument(
            file,
            base64Data,
            '',
            phdStudents,
            preferredRegNo
          );
          analyzedResults.push(fallbackAnalyzed);
        }
      }

      progressPercent.innerText = '100%';
      progressFill.style.width = '100%';
      progressDetail.innerText = 'Analysis complete. Loading verification dashboard...';

      setTimeout(() => {
        renderVerificationTable();
      }, 400);
    };

    // Review & Verification View
    const renderVerificationTable = () => {
      const totalCount = analyzedResults.length;
      const matchedCount = analyzedResults.filter(r => r.selectedRegNo).length;
      const unassignedCount = totalCount - matchedCount;
      const revisionsCount = analyzedResults.filter(r => r.isRevision).length;
      const duplicatesCount = analyzedResults.filter(r => r.isDuplicate).length;

      const scholarOptionsHtml = (selectedReg) => {
        return `<option value="">-- Unassigned (Select Scholar) --</option>` + phdStudents.map(s => `
          <option value="${s.regNo}" ${selectedReg === s.regNo ? 'selected' : ''}>
            ${s.name} (${s.regNo})
          </option>
        `).join('');
      };

      const slotOptionsHtml = (selectedSlotKey) => {
        return DOCUMENT_SLOT_DEFINITIONS.map(def => `
          <option value="${def.key}" ${selectedSlotKey === def.key ? 'selected' : ''}>
            ${def.label}
          </option>
        `).join('');
      };

      const getPreviewPills = (ext, mappings) => {
        const pills = [];
        if (ext.racSupervisor || ext.supervisor) pills.push(`<span class="badge badge-info" title="Supervisor"><i class="fas fa-user-tie"></i> ${ext.racSupervisor || ext.supervisor}</span>`);
        const membersCount = [ext.racMember1, ext.racMember2, ext.racMember3, ext.racMember4, ext.racMember5].filter(Boolean).length;
        if (membersCount > 0) pills.push(`<span class="badge badge-info" title="Committee Members"><i class="fas fa-users"></i> ${membersCount} RGC Members</span>`);
        if (ext.courseName) pills.push(`<span class="badge badge-secondary" title="Course"><i class="fas fa-graduation-cap"></i> ${ext.courseName}</span>`);
        if (ext.synopsisVivaDate) pills.push(`<span class="badge badge-info" title="Synopsis Viva"><i class="fas fa-calendar"></i> Syn Viva: ${ext.synopsisVivaDate}</span>`);
        if (ext.preThesisVivaDate) pills.push(`<span class="badge badge-info" title="Pre-Thesis Viva"><i class="fas fa-calendar"></i> Pre-Thesis: ${ext.preThesisVivaDate}</span>`);
        if (ext.finalVivaDate) pills.push(`<span class="badge badge-info" title="Final Viva"><i class="fas fa-calendar-check"></i> Final Viva: ${ext.finalVivaDate}</span>`);
        if (ext.feeReceiptNo) pills.push(`<span class="badge badge-success" title="Fee Receipt"><i class="fas fa-receipt"></i> Fee: ${ext.feeReceiptNo}</span>`);
        if (ext.plagiarismPercent) pills.push(`<span class="badge badge-warning" title="Plagiarism"><i class="fas fa-percent"></i> Plag: ${ext.plagiarismPercent}</span>`);
        if (ext.marksSGPA || ext.marksCGPA) pills.push(`<span class="badge badge-success" title="Marks"><i class="fas fa-chart-line"></i> SGPA: ${ext.marksSGPA || ext.marksCGPA}</span>`);
        if (ext.orderNumber) pills.push(`<span class="badge badge-secondary" title="Order Ref">${ext.orderNumber}</span>`);

        if (pills.length === 0) return '<span class="text-muted" style="font-size: 0.78rem; font-style: italic;">No milestone attributes</span>';
        return pills.join(' ');
      };

      const tableRowsHtml = analyzedResults.map((item, idx) => {
        const isMatched = !!item.selectedRegNo;
        const confidenceBadge = isMatched
          ? (item.regNoMatched
              ? `<span class="badge badge-success"><i class="fas fa-id-card"></i> RegNo: ${item.selectedRegNo}</span>`
              : (item.status === 'manual'
                  ? `<span class="badge badge-info"><i class="fas fa-user-check"></i> Assigned</span>`
                  : `<span class="badge badge-success"><i class="fas fa-check-circle"></i> ${item.matchMethod}</span>`))
          : `<span class="badge badge-danger" style="animation: pulse 1.5s infinite;"><i class="fas fa-triangle-exclamation"></i> Needs Scholar</span>`;

        const revisionPill = item.isRevision
          ? `<span class="badge badge-primary" style="font-size: 0.72rem; margin-top: 2px;" title="${item.revisionReason}"><i class="fas fa-code-branch"></i> Revision</span>`
          : '';

        const duplicatePill = item.isDuplicate
          ? `<span class="badge badge-warning" style="font-size: 0.72rem; margin-top: 2px;" title="${item.duplicateReason}"><i class="fas fa-clone"></i> Duplicate</span>`
          : '';

        return `
          <tr id="bulk-row-${idx}" style="${!isMatched ? 'background-color: rgba(239, 68, 68, 0.05);' : ''}">
            <td class="text-center" style="width: 45px;">
              <input type="checkbox" class="bulk-item-checkbox" data-idx="${idx}" ${item.included && isMatched ? 'checked' : ''} ${!isMatched ? 'disabled' : ''} style="transform: scale(1.2); cursor: pointer;">
            </td>
            <td style="max-width: 220px;">
              <div class="flex align-center gap-2" style="overflow: hidden;">
                <i class="${item.file.type === 'application/pdf' ? 'fas fa-file-pdf text-danger' : 'fas fa-file-image text-primary'}" style="font-size: 1.15rem;"></i>
                <div style="overflow: hidden;">
                  <strong style="font-size: 0.85rem; display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;" title="${item.fileName}">
                    ${item.fileName}
                  </strong>
                  <div class="flex align-center gap-1 flex-wrap">
                    <span class="text-muted" style="font-size: 0.75rem;">${item.fileSize}</span>
                    ${revisionPill}
                    ${duplicatePill}
                  </div>
                </div>
              </div>
            </td>
            <td style="min-width: 210px;">
              <select class="form-control bulk-scholar-select" data-idx="${idx}" style="font-size: 0.85rem; padding: 0.35rem 0.6rem; height: auto;">
                ${scholarOptionsHtml(item.selectedRegNo)}
              </select>
              <div style="margin-top: 3px;" id="bulk-scholar-badge-${idx}">
                ${confidenceBadge}
              </div>
            </td>
            <td style="min-width: 190px;">
              <select class="form-control bulk-slot-select" data-idx="${idx}" style="font-size: 0.85rem; padding: 0.35rem 0.6rem; height: auto;">
                ${slotOptionsHtml(item.slotKey || item.slot)}
              </select>
              <div style="font-size: 0.74rem; color: var(--text-muted); margin-top: 3px;" id="bulk-slot-folder-${idx}">
                <i class="fas fa-folder"></i> ${item.folder || (VAULT_SLOT_FOLDER_MAP[item.slotKey || item.slot] ? (VAULT_SLOT_FOLDER_MAP[item.slotKey || item.slot].folderName || VAULT_SLOT_FOLDER_MAP[item.slotKey || item.slot].folder) : 'General Scholar Archive')}
              </div>
            </td>
            <td style="max-width: 280px;">
              <div class="flex gap-1 flex-wrap align-center">
                ${getPreviewPills(item.extractedData, item.fieldMappings)}
              </div>
              <div style="margin-top: 4px;">
                <button type="button" class="btn btn-secondary btn-sm bulk-toggle-mappings-btn" data-idx="${idx}" style="font-size: 0.74rem; padding: 0.15rem 0.45rem;">
                  <i class="fas fa-diagram-project"></i> ${(item.fieldMappings || []).length} Mappings & Destinations <i class="fas fa-chevron-down"></i>
                </button>
              </div>
              <!-- Expandable Inline Mappings Accordion -->
              <div id="bulk-mappings-drawer-${idx}" class="d-none" style="margin-top: 0.5rem; background: var(--background); border: 1px solid var(--border); border-radius: var(--radius-xs); padding: 0.5rem; max-height: 180px; overflow-y: auto;">
                ${(item.fieldMappings && item.fieldMappings.length > 0) ? `
                  <table style="width: 100%; font-size: 0.76rem; border-collapse: collapse;">
                    <thead>
                      <tr style="border-bottom: 1px solid var(--border); color: var(--text-muted);">
                        <th style="text-align: left; padding: 2px 4px;">Attribute</th>
                        <th style="text-align: left; padding: 2px 4px;">Extracted</th>
                        <th style="text-align: left; padding: 2px 4px;">Destination Section</th>
                      </tr>
                    </thead>
                    <tbody>
                      ${item.fieldMappings.map(m => `
                        <tr style="border-bottom: 1px solid rgba(0,0,0,0.05);">
                          <td style="padding: 2px 4px; font-weight: 600;">${m.label}</td>
                          <td style="padding: 2px 4px; color: var(--primary);">${m.extracted}</td>
                          <td style="padding: 2px 4px; color: var(--text-muted);">${m.tabLabel} &rsaquo; ${m.displayLocation}</td>
                        </tr>
                      `).join('')}
                    </tbody>
                  </table>
                ` : '<div class="text-muted" style="font-size: 0.76rem;">No attribute mappings</div>'}
              </div>
            </td>
            <td class="text-center" id="bulk-status-${idx}" style="width: 110px;">
              <span class="badge badge-secondary" style="font-size: 0.76rem;">
                ${(item.classification && item.classification.confidence ? item.classification.confidence : 'medium').toUpperCase()}
              </span>
            </td>
          </tr>
        `;
      }).join('');

      const reviewHtml = `
        <div class="flex-column gap-3 animate-fade-in" style="font-size: 0.92rem;">
          <!-- Metrics Banner -->
          <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(170px, 1fr)); gap: 0.75rem;">
            <div style="background: var(--surface); border: 1px solid var(--border); padding: 0.75rem 1rem; border-radius: var(--radius-sm); display: flex; align-items: center; justify-content: space-between;">
              <span class="text-muted">Total Files:</span>
              <strong style="font-size: 1.15rem; color: var(--text);">${totalCount}</strong>
            </div>
            <div style="background: rgba(46, 211, 183, 0.08); border: 1px solid rgba(46, 211, 183, 0.3); padding: 0.75rem 1rem; border-radius: var(--radius-sm); display: flex; align-items: center; justify-content: space-between;">
              <span style="color: var(--primary); font-weight: 600;"><i class="fas fa-check-circle"></i> Matched:</span>
              <strong style="font-size: 1.15rem; color: var(--primary);" id="bulk-stat-matched">${matchedCount}</strong>
            </div>
            <div style="background: rgba(239, 68, 68, 0.08); border: 1px solid rgba(239, 68, 68, 0.3); padding: 0.75rem 1rem; border-radius: var(--radius-sm); display: flex; align-items: center; justify-content: space-between;">
              <span style="color: var(--danger); font-weight: 600;"><i class="fas fa-triangle-exclamation"></i> Action Required:</span>
              <strong style="font-size: 1.15rem; color: var(--danger);" id="bulk-stat-unassigned">${unassignedCount}</strong>
            </div>
            <div style="background: rgba(59, 130, 246, 0.08); border: 1px solid rgba(59, 130, 246, 0.3); padding: 0.75rem 1rem; border-radius: var(--radius-sm); display: flex; align-items: center; justify-content: space-between;">
              <span style="color: #2563eb; font-weight: 600;"><i class="fas fa-code-branch"></i> Revisions:</span>
              <strong style="font-size: 1.15rem; color: #2563eb;">${revisionsCount}</strong>
            </div>
            <div style="background: rgba(245, 158, 11, 0.08); border: 1px solid rgba(245, 158, 11, 0.3); padding: 0.75rem 1rem; border-radius: var(--radius-sm); display: flex; align-items: center; justify-content: space-between;">
              <span style="color: #b45309; font-weight: 600;"><i class="fas fa-clone"></i> Duplicates:</span>
              <strong style="font-size: 1.15rem; color: #b45309;">${duplicatesCount}</strong>
            </div>
          </div>

          ${unassignedCount > 0 ? `
            <div style="padding: 0.75rem 1rem; background: rgba(245, 158, 11, 0.1); border-left: 4px solid var(--warning); border-radius: var(--radius-sm); font-size: 0.85rem; color: var(--text);">
              <i class="fas fa-shield-halved text-warning"></i> <strong>Safety Verification Required:</strong>
              ${unassignedCount} document(s) could not be matched automatically. Please assign the correct PhD scholar in the dropdown below before finalizing. <em>No document will be assigned to the wrong student.</em>
            </div>
          ` : `
            <div style="padding: 0.85rem 1.15rem; background: rgba(46, 211, 183, 0.12); border-left: 4px solid var(--primary); border-radius: var(--radius-sm); font-size: 0.9rem; color: var(--text);">
              <div style="font-weight: 700; color: var(--primary);"><i class="fas fa-circle-check"></i> All ${totalCount} Documents Automatically Identified & Categorized!</div>
              <div style="margin-top: 0.25rem;">
                Each document was automatically matched to the correct PhD Scholar and Vault Folder with all milestone attributes extracted. No manual selection required. Click <strong>Ingest All Identified Documents</strong> below to finalize.
              </div>
            </div>
          `}

          <!-- Review Table -->
          <div class="table-container" style="max-height: 380px; overflow-y: auto; border: 1px solid var(--border); border-radius: var(--radius-sm);">
            <table class="data-table" style="font-size: 0.85rem; margin-bottom: 0;">
              <thead>
                <tr style="position: sticky; top: 0; background: var(--surface); z-index: 2;">
                  <th class="text-center" style="width: 45px;">
                    <input type="checkbox" id="bulk-select-all" style="transform: scale(1.2); cursor: pointer;" title="Select / Deselect All">
                  </th>
                  <th>Document File</th>
                  <th>Assigned PhD Scholar <span class="text-danger">*</span></th>
                  <th>Target Vault Slot & Folder</th>
                  <th>Information Destinations & Mappings</th>
                  <th class="text-center">Confidence</th>
                </tr>
              </thead>
              <tbody id="bulk-review-tbody">
                ${tableRowsHtml}
              </tbody>
            </table>
          </div>

          <!-- Bottom Actions -->
          <div class="flex justify-between align-center flex-wrap gap-2" style="border-top: 1px solid var(--border); padding-top: 1rem; margin-top: 0.5rem;">
            <button type="button" class="btn btn-secondary" id="bulk-back-to-upload-btn">
              <i class="fas fa-arrow-left"></i> Add More Files
            </button>
            <div class="flex gap-2 align-center">
              <button type="button" class="btn btn-secondary" id="bulk-review-cancel-btn">Cancel</button>
              <button type="button" class="btn btn-primary" id="bulk-commit-ingest-btn" style="background: #9333ea; border-color: #9333ea;">
                <i class="fas fa-check-double"></i> Ingest All Identified Documents (<span id="bulk-final-count">0</span>)
              </button>
            </div>
          </div>
        </div>
      `;

      document.getElementById('modal-body-content').innerHTML = reviewHtml;

      const refreshFinalButtonCount = () => {
        const approvedCount = analyzedResults.filter(r => r.included && r.selectedRegNo).length;
        const commitBtn = document.getElementById('bulk-commit-ingest-btn');
        const finalCountSpan = document.getElementById('bulk-final-count');
        if (finalCountSpan) finalCountSpan.innerText = String(approvedCount);
        if (commitBtn) commitBtn.disabled = approvedCount === 0;

        const matchedNow = analyzedResults.filter(r => r.selectedRegNo).length;
        const unassignedNow = analyzedResults.length - matchedNow;
        const statMatched = document.getElementById('bulk-stat-matched');
        const statUnassigned = document.getElementById('bulk-stat-unassigned');
        if (statMatched) statMatched.innerText = String(matchedNow);
        if (statUnassigned) statUnassigned.innerText = String(unassignedNow);
      };

      refreshFinalButtonCount();

      // Checkbox interactions
      document.querySelectorAll('.bulk-item-checkbox').forEach(cb => {
        cb.onchange = (e) => {
          const idx = parseInt(e.target.getAttribute('data-idx'));
          analyzedResults[idx].included = e.target.checked;
          refreshFinalButtonCount();
        };
      });

      const selectAllCb = document.getElementById('bulk-select-all');
      if (selectAllCb) {
        selectAllCb.checked = analyzedResults.every(r => !r.selectedRegNo || r.included);
        selectAllCb.onchange = (e) => {
          const check = e.target.checked;
          document.querySelectorAll('.bulk-item-checkbox').forEach(cb => {
            if (!cb.disabled) {
              cb.checked = check;
              const idx = parseInt(cb.getAttribute('data-idx'));
              analyzedResults[idx].included = check;
            }
          });
          refreshFinalButtonCount();
        };
      }

      // Scholar dropdown changes - recomputes field mappings
      document.querySelectorAll('.bulk-scholar-select').forEach(sel => {
        sel.onchange = (e) => {
          const idx = parseInt(e.target.getAttribute('data-idx'));
          const reg = e.target.value;
          analyzedResults[idx].selectedRegNo = reg;
          const newStudent = phdStudents.find(s => s.regNo === reg);
          analyzedResults[idx].student = newStudent;
          analyzedResults[idx].matchedStudent = newStudent;

          if (newStudent) {
            analyzedResults[idx].fieldMappings = SmartDocumentClassifier.computeFieldMappings(analyzedResults[idx].extractedData, newStudent);
          }

          const rowCb = document.querySelector(`.bulk-item-checkbox[data-idx="${idx}"]`);
          const badgeEl = document.getElementById(`bulk-scholar-badge-${idx}`);
          const rowEl = document.getElementById(`bulk-row-${idx}`);

          if (reg) {
            analyzedResults[idx].status = 'manual';
            analyzedResults[idx].included = true;
            if (rowCb) {
              rowCb.disabled = false;
              rowCb.checked = true;
            }
            if (badgeEl) {
              badgeEl.innerHTML = `<span class="badge badge-info"><i class="fas fa-user-check"></i> Assigned</span>`;
            }
            if (rowEl) rowEl.style.backgroundColor = '';
          } else {
            analyzedResults[idx].status = 'unassigned';
            analyzedResults[idx].included = false;
            if (rowCb) {
              rowCb.disabled = true;
              rowCb.checked = false;
            }
            if (badgeEl) {
              badgeEl.innerHTML = `<span class="badge badge-danger"><i class="fas fa-triangle-exclamation"></i> Needs Scholar</span>`;
            }
            if (rowEl) rowEl.style.backgroundColor = 'rgba(239, 68, 68, 0.05)';
          }
          refreshFinalButtonCount();
        };
      });

      // Slot dropdown changes
      document.querySelectorAll('.bulk-slot-select').forEach(sel => {
        sel.onchange = (e) => {
          const idx = parseInt(e.target.getAttribute('data-idx'));
          const slot = e.target.value;
          analyzedResults[idx].selectedSlot = slot;
          analyzedResults[idx].slotKey = slot;
          const folderMeta = (VAULT_SLOT_FOLDER_MAP && VAULT_SLOT_FOLDER_MAP[slot]) ? VAULT_SLOT_FOLDER_MAP[slot] : null;
          const folderEl = document.getElementById(`bulk-slot-folder-${idx}`);
          if (folderEl && folderMeta) {
            folderEl.innerHTML = `<i class="fas fa-folder"></i> ${folderMeta.folderName || folderMeta.folder || 'General Scholar Archive'}`;
          }
        };
      });

      // Expandable Mappings Accordion toggle
      document.querySelectorAll('.bulk-toggle-mappings-btn').forEach(btn => {
        btn.onclick = (e) => {
          const idx = btn.getAttribute('data-idx');
          const drawer = document.getElementById(`bulk-mappings-drawer-${idx}`);
          if (drawer) {
            drawer.classList.toggle('d-none');
            const isOpen = !drawer.classList.contains('d-none');
            btn.querySelector('.fa-chevron-down, .fa-chevron-up')?.classList.replace(isOpen ? 'fa-chevron-down' : 'fa-chevron-up', isOpen ? 'fa-chevron-up' : 'fa-chevron-down');
          }
        };
      });

      document.getElementById('bulk-back-to-upload-btn').onclick = () => {
        document.getElementById('modal-body-content').innerHTML = renderFileSelectView();
        window.openBulkPhdDocumentIngestModal(preferredRegNo, appController);
      };

      document.getElementById('bulk-review-cancel-btn').onclick = () => {
        cleanupModalStyles();
        UI.closeModal();
      };

      // Commit & Ingest Action - Unified through VaultDB.commitDocumentIngestion
      document.getElementById('bulk-commit-ingest-btn').onclick = async () => {
        const approvedItems = analyzedResults.filter(r => r.included && r.selectedRegNo);
        if (approvedItems.length === 0) {
          appController.showToast('Please select at least one document with an assigned scholar.', 'warning');
          return;
        }

        const commitBtn = document.getElementById('bulk-commit-ingest-btn');
        commitBtn.disabled = true;
        commitBtn.innerHTML = `<i class="fas fa-spinner fa-spin"></i> Ingesting Documents...`;

        let ingestedCount = 0;
        const affectedScholars = new Set();

        for (let i = 0; i < approvedItems.length; i++) {
          const item = approvedItems[i];
          const fieldUpdates = {};
          (item.fieldMappings || []).forEach(m => {
            fieldUpdates[m.key] = m.extracted;
          });
          if (item.extractedData) {
            for (const [k, v] of Object.entries(item.extractedData)) {
              if (k !== 'regNo' && k !== 'scholarName' && fieldUpdates[k] === undefined && v !== undefined && v !== null && String(v).trim() !== '') {
                fieldUpdates[k] = v;
              }
            }
          }

          await VaultDB.commitDocumentIngestion(item.selectedRegNo, {
            fileName: item.fileName,
            fileBase64: item.base64Data,
            slotKey: item.selectedSlot || item.slotKey || item.slot,
            isRevision: item.isRevision,
            revisionReason: item.revisionReason
          }, fieldUpdates, session);

          affectedScholars.add(item.selectedRegNo);
          ingestedCount++;
        }

        cleanupModalStyles();
        UI.closeModal();

        appController.showToast(`Bulk Ingest Complete: Successfully saved ${ingestedCount} documents across ${affectedScholars.size} PhD scholars! All vaults and profile sections updated.`, 'success');

        if (affectedScholars.size === 1) {
          const singleRegNo = Array.from(affectedScholars)[0];
          appController.selectedPhdRegNo = singleRegNo;
          if (approvedItems.length === 1) {
            const slotUsed = approvedItems[0].selectedSlot || approvedItems[0].slotKey || approvedItems[0].slot;
            const slotDef = DOCUMENT_SLOT_DEFINITIONS.find(d => d.key === slotUsed);
            if (appController.activePhdTab !== 'vault') {
              appController.activePhdTab = (slotDef && slotDef.tab) ? slotDef.tab : 'vault';
            }
          } else {
            appController.activePhdTab = 'vault';
          }
          appController.navigateTo('phd_profile_detail');
        } else {
          appController.navigateTo(appController.currentView);
        }
      };
    };

  } catch (err) {
    console.error('Bulk Document Ingest initialization failed:', err);
    appController.showToast(`Bulk upload error: ${err.message}`, 'danger');
  }
};

window.triggerDocumentAutoExtraction = async function(base64Data, fileName, regNo, appController) {
  try {
    appController.showToast('AI Auto-Extraction: Extracting text from file...', 'info');
    const text = await extractTextFromFile(base64Data);
    if (!text) {
      console.log('No text extracted from file.');
      return;
    }

    let extractedData = {};
    const apiKey = localStorage.getItem('gemini_api_key');
    if (apiKey) {
      appController.showToast('AI Auto-Extraction: Analyzing document via Gemini...', 'info');
      try {
        extractedData = await callGeminiAI(text, apiKey);
      } catch (err) {
        console.error('Gemini extraction failed, falling back to local Regex:', err);
        appController.showToast('Gemini API failed, falling back to local text parser...', 'warning');
        extractedData = parseTextWithRegex(text);
      }
    } else {
      appController.showToast('AI Auto-Extraction: Scanning document via local rules...', 'info');
      extractedData = parseTextWithRegex(text);
    }

    const student = await VaultDB.get('students', regNo);
    if (!student) return;

    const fieldsToUpdate = {};
    const labelMapping = {
      supervisor: 'Research Supervisor',
      coSupervisor: 'Co-Supervisor',
      orderNumber: 'Order / Notification Ref No',
      guideAllocationDate: 'Guide Allocation Date',
      racChairman: 'Committee Chairperson',
      racSupervisor: 'RGC Supervisor (Convener)',
      racMember1: 'RGC Member 1',
      racMember2: 'RGC Member 2',
      racMember3: 'RGC Member 3',
      racMember4: 'RGC Member 4',
      racMember5: 'RGC Member 5',
      racExternal: 'External Expert / Member',
      rgcRevisionNote: 'Committee Revision Note',
      admissionDate: 'Admission Date',
      courseworkCompletionDate: 'Coursework Completion Date',
      comprehensiveExamDate: 'Comprehensive Exam Date',
      synopsisSubmissionDate: 'Synopsis Submission Date',
      synopsisPresentationDate: 'Synopsis Presentation Date',
      synopsisApprovalDate: 'Synopsis Approval Date',
      thesisSubmissionDate: 'Thesis Submission Date',
      vivaDate: 'Viva Voce Date',
      degreeAwardDate: 'Degree Award Date',
      nocNumber: 'NOC Number',
      nocIssueDate: 'NOC Issue Date',
      nocPurpose: 'NOC Purpose'
    };

    Object.keys(labelMapping).forEach(key => {
      const extractedVal = extractedData[key] !== undefined ? String(extractedData[key]).trim() : '';
      if (extractedVal) {
        const currentVal = student[key] !== undefined ? String(student[key]).trim() : '';
        if (extractedVal !== currentVal) {
          fieldsToUpdate[key] = {
            current: currentVal || '(Empty)',
            extracted: extractedVal
          };
        }
      }
    });

    const diffKeys = Object.keys(fieldsToUpdate);
    if (diffKeys.length === 0) {
      appController.showToast('AI Auto-Extraction: Document matched current profile. No updates needed.', 'success');
      return;
    }

    const modalBodyHtml = `
      <div class="flex-column gap-3 animate-fade-in" style="font-size: 0.9rem;">
        <p class="text-muted">The system has scanned the uploaded file and extracted new information. Please review the details below before updating the candidate's profile:</p>
        
        <div class="table-container">
          <table class="data-table" style="font-size: 0.85rem;">
            <thead>
              <tr>
                <th>Field / Attribute</th>
                <th>Current Value</th>
                <th>Extracted Value</th>
                <th class="text-center">Apply</th>
              </tr>
            </thead>
            <tbody>
              ${diffKeys.map(key => `
                <tr>
                  <td><strong>${labelMapping[key]}</strong></td>
                  <td class="text-muted">${fieldsToUpdate[key].current}</td>
                  <td class="font-bold text-primary">${fieldsToUpdate[key].extracted}</td>
                  <td class="text-center">
                    <input type="checkbox" class="ai-apply-field-checkbox" data-key="${key}" data-val="${fieldsToUpdate[key].extracted.replace(/'/g, "\\'")}" checked style="transform: scale(1.2); cursor: pointer;">
                  </td>
                </tr>
              `).join('')}
            </tbody>
          </table>
        </div>

        <div class="flex justify-end gap-2" style="margin-top: 1rem;">
          <button id="ai-reject-updates-btn" class="btn btn-secondary btn-sm">Discard Changes</button>
          <button id="ai-confirm-updates-btn" class="btn btn-primary btn-sm">Save & Update Profile</button>
        </div>
      </div>
    `;

    const modalEl = document.getElementById('app-modal');
    if (modalEl) {
      document.getElementById('modal-title-text').innerText = 'AI Document Scan: Information Review';
      document.getElementById('modal-body-content').innerHTML = modalBodyHtml;
      modalEl.classList.remove('d-none');
    }

    document.getElementById('ai-reject-updates-btn').onclick = () => {
      if (modalEl) modalEl.classList.add('d-none');
    };
    
    document.getElementById('ai-confirm-updates-btn').onclick = async () => {
      const checkboxes = document.querySelectorAll('.ai-apply-field-checkbox');
      let updatedCount = 0;
      
      checkboxes.forEach(cb => {
        if (cb.checked) {
          const key = cb.getAttribute('data-key');
          const val = cb.getAttribute('data-val');
          student[key] = val;
          updatedCount++;
        }
      });

      if (updatedCount > 0) {
        await VaultDB.put('students', student);
        await VaultDB.addLog(appController.session.username, appController.session.name, 'AI_AUTO_EXTRACT_PROFILE', `AI automatically updated ${updatedCount} profile fields for candidate: ${student.name} from document ${fileName}`);
        appController.showToast(`Successfully updated ${updatedCount} candidate profile fields!`, 'success');
      }

      if (modalEl) modalEl.classList.add('d-none');
      appController.navigateTo('phd_profile_detail');
    };

  } catch (err) {
    console.error('Auto-extraction failed:', err);
    appController.showToast(`Auto-extraction failed: ${err.message}`, 'danger');
  }
};

export class UI {
  static async loadDocxLibraries() {
    await Promise.all([
      loadScript('https://cdnjs.cloudflare.com/ajax/libs/pizzip/3.1.4/pizzip.min.js'),
      loadScript('https://cdnjs.cloudflare.com/ajax/libs/docxtemplater/3.37.12/docxtemplater.min.js')
    ]);
  }

  // Render Login Page HTML
  static renderLogin() {
    const savedTheme = localStorage.getItem('ysaicds_theme');
    const isDark = savedTheme === 'dark' || (!savedTheme && window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches);
    return `
      <div class="login-container">
        <div class="login-card animate-fade-in">
          <button id="theme-toggle-login" title="Toggle theme" style="position: absolute; right: 1.5rem; top: 1.5rem;">
            <i class="fas fa-${isDark ? 'sun' : 'moon'}"></i>
          </button>
          
          <div class="login-header">
            <div class="login-brand-logo-container">
              <img src="images/ysaicds-logo.jpg" alt="YSAICDS Logo" class="login-brand-logo">
            </div>
            <div class="login-subtitle" style="margin-top: 0.5rem;">Department Information &amp; Document Management System</div>
          </div>
          
          <form id="login-form">
            <div class="form-group">
              <label for="email" class="form-label">Username / Employee ID / Registration Number</label>
              <div class="input-wrapper">
                <i class="fas fa-id-badge input-icon"></i>
                <input type="text" id="email" class="form-control" placeholder="e.g. SU5147, SU6201, 24BCA001, or email" required autocomplete="username">
              </div>
            </div>
            
            <div class="form-group" style="margin-bottom: 1.5rem;">
              <div class="flex justify-between align-center" style="margin-bottom: 0.4rem;">
                <label for="password" class="form-label" style="margin-bottom: 0;">Password</label>
                <button type="button" id="forgot-password-btn" style="background: none; border: none; color: var(--primary); font-size: 0.82rem; font-weight: 600; cursor: pointer; padding: 0;">
                  Forgot Password?
                </button>
              </div>
              <div class="input-wrapper">
                <i class="fas fa-lock input-icon"></i>
                <input type="password" id="password" class="form-control has-toggle" placeholder="••••••••" required autocomplete="current-password">
                <button type="button" id="toggle-password-visibility" class="password-toggle-btn" aria-label="Show password" aria-pressed="false" title="Show password">
                  <i class="fas fa-eye" aria-hidden="true"></i>
                </button>
              </div>
            </div>
            
            <button type="submit" class="btn btn-primary w-100" style="padding: 0.8rem; margin-top: 0.5rem; font-size: 1rem;">
              Sign In &nbsp;<i class="fas fa-arrow-right"></i>
            </button>
          </form>
          
          <div class="text-center" style="font-size: 0.82rem; color: var(--text-muted); border-top: 1px solid var(--border); padding-top: 1.25rem;">
            <div>
              <i class="fas fa-shield-halved" style="color: var(--primary); margin-right: 0.35rem;"></i>
              Secure Role-Based Access &bull; YSAICDS Vault v2.0.0
            </div>
            <div style="font-size: 0.74rem; margin-top: 0.35rem; opacity: 0.85;">
              Built for YSAICDS, Shoolini University &bull; Maintained by Saurav Sharma
            </div>
          </div>
        </div>
      </div>

      <div id="app-modal" class="modal-overlay">
        <div class="modal-content animate-slide-in">
          <div class="modal-header">
            <h5 class="modal-title" id="modal-title-text">Modal Title</h5>
            <button class="close-btn" id="modal-close-icon">&times;</button>
          </div>
          <div class="modal-body" id="modal-body-content"></div>
        </div>
      </div>
    `;
  }

  // Render Shell Structure HTML
  static renderShell(session, currentView) {
    const isStudent = session.role === 'student';
    const canViewDashboard = Auth.hasPermission('dashboard.view');
    const canViewStudents = Auth.hasPermission('students.view');
    const canViewPhd = Auth.hasPermission('phd.view');
    const canViewFaculty = Auth.hasPermission('faculty.view') || Auth.hasPermission('faculty.profile');
    const canViewStaff = Auth.hasPermission('staff.view') || Auth.hasPermission('staff.profile');
    const canViewVault = Auth.hasPermission('vault.view');
    const canViewTemplates = Auth.hasPermission('templates.view');
    const canManageUsersOrPerms = Auth.hasPermission('admin.users.manage') || Auth.hasPermission('admin.permissions.manage');
    const canViewLogs = Auth.hasPermission('admin.logs.view');
    const canViewSettings = Auth.hasPermission('admin.settings.view') || Auth.hasPermission('admin.settings.modify');
    const showAdminSection = canManageUsersOrPerms || canViewLogs || canViewSettings;

    // Get initials for profile avatar
    const initials = session.name ? session.name.split(' ').map(n => n[0]).join('').toUpperCase() : 'U';

    const savedTheme = localStorage.getItem('ysaicds_theme');
    const isDark = savedTheme === 'dark' || (!savedTheme && window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches);
    return `
      <div class="app-shell">
        <!-- Sidebar Navigation -->
        <aside class="sidebar">
          <div class="sidebar-header">
            <div class="sidebar-logo">
              <img src="images/ysaicds-logo.jpg" alt="YSAICDS Logo" class="sidebar-brand-logo">
              <div class="logo-text-sidebar">YSAICDS <span>Vault</span></div>
            </div>
          </div>
          
          <nav class="sidebar-menu">
            ${isStudent ? `
              <div class="menu-category">Student Portal</div>
              <div class="menu-item ${currentView === 'student_portal' ? 'active' : ''}" data-view="student_portal">
                <i class="fas fa-user-graduate"></i> My Vault Profile
              </div>
            ` : `
              <div class="menu-category">Core</div>
              ${canViewDashboard ? `
                <div class="menu-item ${currentView === 'dashboard' ? 'active' : ''}" data-view="dashboard">
                  <i class="fas fa-chart-line"></i> Dashboard
                </div>
              ` : ''}
              ${canViewStudents ? `
                <div class="menu-item ${currentView === 'ug_students' ? 'active' : ''}" data-view="ug_students">
                  <i class="fas fa-graduation-cap"></i> UG Students
                </div>
                <div class="menu-item ${currentView === 'pg_students' ? 'active' : ''}" data-view="pg_students">
                  <i class="fas fa-user-graduate"></i> PG Students
                </div>
              ` : ''}
              ${canViewPhd ? `
                <div class="menu-item ${currentView === 'phd_students' || currentView.startsWith('phd_profile_') ? 'active' : ''}" data-view="phd_students">
                  <i class="fas fa-university"></i> PhD Scholars
                </div>
              ` : ''}

              ${(canViewFaculty || canViewStaff) ? `<div class="menu-category">Directory</div>` : ''}
              ${canViewFaculty ? `
                <div class="menu-item ${currentView === 'faculty' ? 'active' : ''}" data-view="faculty">
                  <i class="fas fa-user-tie"></i> Faculty Members
                </div>
              ` : ''}
              ${canViewStaff ? `
                <div class="menu-item ${currentView === 'staff' ? 'active' : ''}" data-view="staff">
                  <i class="fas fa-users-cog"></i> Staff Directory
                </div>
              ` : ''}

              ${(canViewVault || canViewTemplates) ? `<div class="menu-category">Documents</div>` : ''}
              ${canViewVault ? `
                <div class="menu-item ${currentView === 'documents' ? 'active' : ''}" data-view="documents">
                  <i class="fas fa-folder-open"></i> Repository
                </div>
              ` : ''}
              ${canViewTemplates ? `
                <div class="menu-item ${currentView === 'templates' ? 'active' : ''}" data-view="templates">
                  <i class="fas fa-file-contract"></i> Doc Templates
                </div>
              ` : ''}

              ${showAdminSection ? `
                <div class="menu-category">Administration</div>
                ${canManageUsersOrPerms ? `
                  <div class="menu-item ${currentView === 'admin_users' ? 'active' : ''}" data-view="admin_users">
                    <i class="fas fa-users-crown"></i> ${Auth.hasPermission('admin.permissions.manage') ? 'Users & Permissions' : 'User Accounts'}
                  </div>
                ` : ''}
                ${canViewLogs ? `
                  <div class="menu-item ${currentView === 'admin_logs' ? 'active' : ''}" data-view="admin_logs">
                    <i class="fas fa-history"></i> Audit Logs
                  </div>
                ` : ''}
                ${canViewSettings ? `
                  <div class="menu-item ${currentView === 'admin_backups' ? 'active' : ''}" data-view="admin_backups">
                    <i class="fas fa-download"></i> Settings & Backup
                  </div>
                ` : ''}
              ` : ''}
            `}
          </nav>
          
          <div class="sidebar-footer">
            <div class="user-badge" id="user-badge-action" style="position: relative; cursor: pointer;">
              <div class="user-avatar">${initials}</div>
              <div class="user-info">
                <span class="user-name">${session.name}</span>
                <span class="user-role">${session.role.replace('_', ' ')}</span>
              </div>
              
              <!-- Profile dropdown panel -->
              <div id="profile-dropdown" class="panel d-none" style="position: absolute; bottom: 105%; left: 0.5rem; right: 0.5rem; z-index: 1000; padding: 0.75rem; margin-bottom: 0;">
                <div class="user-role" style="font-weight: 700; margin-bottom: 0.5rem; border-bottom: 1px solid var(--border); padding-bottom: 0.25rem;">
                  Session Details
                </div>
                <div style="font-size: 0.78rem; margin-bottom: 0.25rem; color: var(--text-muted); word-break: break-all;">
                  Login ID: <strong style="font-family: monospace;">${session.username}</strong>
                </div>
                <div style="font-size: 0.78rem; margin-bottom: 0.75rem; color: var(--text-muted); word-break: break-all;">
                  Email: ${session.email || session.username}
                </div>
                <button id="about-app-btn" class="btn btn-secondary btn-sm w-100" style="margin-bottom: 0.45rem;">
                  <i class="fas fa-circle-info"></i> About &amp; Privacy
                </button>
                <button id="change-password-btn" class="btn btn-secondary btn-sm w-100" style="margin-bottom: 0.45rem;">
                  <i class="fas fa-key"></i> Change Password
                </button>
                <button id="logout-btn" class="btn btn-danger btn-sm w-100">
                  <i class="fas fa-sign-out-alt"></i> Sign Out
                </button>
              </div>
            </div>
          </div>
        </aside>

        <!-- Main Workspace Area -->
        <main class="main-wrapper">
          <!-- Top Header Navigation -->
          <header class="main-header">
            <div class="header-left">
              <button id="sidebar-toggle" class="btn btn-secondary btn-icon" style="display: none; border-radius: 50%;">
                <i class="fas fa-bars"></i>
              </button>
              <nav id="breadcrumb-container" class="breadcrumb-nav" style="margin-bottom: 0;"></nav>
            </div>
            
            <div class="header-right">
              ${!isStudent ? `
                <div class="search-box">
                  <i class="fas fa-search"></i>
                  <input type="text" id="global-search-input" placeholder="Global search...">
                </div>
              ` : ''}
              
              <button id="theme-toggle-app" title="Toggle theme (${isDark ? 'Switch to Light' : 'Switch to Dark'})">
                <i class="fas fa-${isDark ? 'sun' : 'moon'}"></i>
              </button>
              
              <div style="position: relative;">
                <button class="header-btn" title="Notifications">
                  <i class="fas fa-bell"></i>
                </button>
              </div>
            </div>
          </header>

          <!-- Core view mounts -->
          <div id="content-area" class="content-body animate-fade-in"></div>

          <footer class="app-footer" style="padding: 0.85rem 1.5rem 1.25rem; font-size: 0.78rem; color: var(--text-muted); border-top: 1px solid var(--border); display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 0.5rem;">
            <span>YSAICDS Vault v2.0.0 &bull; Built for Yogananda School of AI, Computer and Data Sciences (YSAICDS), Shoolini University</span>
            <span>
              &copy; 2026 Saurav Sharma &bull;
              <button type="button" id="footer-about-btn" style="background:none;border:none;color:var(--primary);cursor:pointer;padding:0;font-size:inherit;font-weight:600;">About &amp; Privacy</button>
            </span>
          </footer>
        </main>
      </div>
      
      <!-- Reusable Modal Layout container -->
      <div id="app-modal" class="modal-overlay">
        <div class="modal-content animate-slide-in">
          <div class="modal-header">
            <h5 class="modal-title" id="modal-title-text">Modal Title</h5>
            <button class="close-btn" id="modal-close-icon">&times;</button>
          </div>
          <div class="modal-body" id="modal-body-content"></div>
        </div>
      </div>
    `;
  }

  // Generate Page HTML based on current active view route
  static async renderPage(viewName, appController) {
    const session = Auth.getCurrentSession();

    switch (viewName) {
      case 'dashboard': {
        const students = await VaultDB.getAll('students');
        const faculty = await VaultDB.getAll('faculty');
        const staff = await VaultDB.getAll('staff');
        const documents = await VaultDB.getAll('documents');
        const logs = await VaultDB.getAll('activity_logs');

        // Filter student counts
        const totalUG = students.filter(s => s.type === 'UG').length;
        const totalPG = students.filter(s => s.type === 'PG').length;
        const phdStudents = students.filter(s => s.type === 'PhD');
        
        const activePhdCount = phdStudents.filter(s => s.status === 'active' || !s.status).length;
        const passedOutPhdCount = phdStudents.filter(s => s.status === 'passed_out').length;
        const dropoutPhdCount = phdStudents.filter(s => s.status === 'dropout').length;
        const withdrawnPhdCount = phdStudents.filter(s => s.status === 'withdrawn').length;
        const removedPhdCount = phdStudents.filter(s => s.status === 'removed').length;
        const rusticatedPhdCount = phdStudents.filter(s => s.status === 'rusticated').length;
        const totalArchivedPhdCount = phdStudents.length - activePhdCount;

        const totalPhD = activePhdCount;
        const nocCount = students.filter(s => s.nocIssued === 'yes').length;

        // Fetch settings metadata
        const noticesSetting = await VaultDB.get('settings', 'notices');
        const notices = noticesSetting ? noticesSetting.value : [];
        const tasksSetting = await VaultDB.get('settings', 'tasks');
        const tasks = tasksSetting ? tasksSetting.value : [];
        const deadlinesSetting = await VaultDB.get('settings', 'deadlines');
        const deadlines = deadlinesSetting ? deadlinesSetting.value : [];

        // Sort logs descending (newest 5)
        const recentLogs = [...logs].sort((a, b) => new Date(b.timestamp) - new Date(a.timestamp)).slice(0, 5);

        // SVG Donut Chart logic variables
        const totalStudents = totalUG + totalPG + totalPhD;
        let ugPct = 0, pgPct = 0, phdPct = 0;
        if (totalStudents > 0) {
          ugPct = Math.round((totalUG / totalStudents) * 100);
          pgPct = Math.round((totalPG / totalStudents) * 100);
          phdPct = Math.round((totalPhD / totalStudents) * 100);
        }

        return `
          <div class="panel animate-fade-in" style="background: linear-gradient(90deg, rgba(15, 23, 42, 0.90) 0%, rgba(15, 23, 42, 0.78) 55%, rgba(15, 23, 42, 0.45) 100%), url('images/dashboard-bg.jpg') center / cover no-repeat; border-left: 5px solid var(--primary); position: relative; overflow: hidden; min-height: 120px;">
            <div class="flex justify-between align-center flex-wrap gap-2">
              <div>
                <h2 style="font-size: 1.75rem; font-weight: 800; color: #ffffff; text-shadow: 0 1px 3px rgba(0,0,0,0.4);">YSAICDS Vault Dashboard</h2>
                <p style="margin-top: 0.25rem; color: #e2e8f0;">
                  Welcome back, <strong>${session.name}</strong>. Accessing Vault under the <strong>${session.role.replace('_', ' ').toUpperCase()}</strong> security profile.
                </p>
              </div>
              <div class="text-right">
                <span class="badge badge-success" style="font-size: 0.8rem; padding: 0.5rem 1rem;"><i class="fas fa-shield-check"></i> System Online</span>
                <div style="font-size: 0.8rem; color: #cbd5e1; margin-top: 0.4rem;">Time: ${new Date().toLocaleDateString(undefined, { weekday: 'long', year: 'numeric', month: 'long', day: 'numeric' })}</div>
              </div>
            </div>
          </div>

          <!-- Counter Cards Grid -->
          ${Auth.hasPermission('dashboard.stats') ? `
          <div class="dashboard-grid">
            <div class="widget-card">
              <div class="widget-info">
                <span class="widget-title">UG Students</span>
                <span class="widget-value">${totalUG}</span>
              </div>
              <div class="widget-icon primary"><i class="fas fa-graduation-cap"></i></div>
            </div>
            <div class="widget-card">
              <div class="widget-info">
                <span class="widget-title">PG Students</span>
                <span class="widget-value">${totalPG}</span>
              </div>
              <div class="widget-icon primary"><i class="fas fa-user-graduate"></i></div>
            </div>
            <div class="widget-card">
              <div class="widget-info">
                <span class="widget-title">PhD Scholars</span>
                <span class="widget-value">${totalPhD}</span>
              </div>
              <div class="widget-icon secondary"><i class="fas fa-university" style="color: var(--secondary);"></i></div>
            </div>
            <div class="widget-card" ${Auth.hasPermission('dashboard.quick_nav') ? `style="cursor: pointer;" onclick="window.appController ? window.appController.navigateTo('faculty') : app.navigateTo('faculty')"` : ''}>
              <div class="widget-info">
                <span class="widget-title">Faculty</span>
                <span class="widget-value">${faculty.length}</span>
              </div>
              <div class="widget-icon success"><i class="fas fa-user-tie"></i></div>
            </div>
            <div class="widget-card">
              <div class="widget-info">
                <span class="widget-title">Staff Members</span>
                <span class="widget-value">${staff.length}</span>
              </div>
              <div class="widget-icon info"><i class="fas fa-users-cog"></i></div>
            </div>
            <div class="widget-card">
              <div class="widget-info">
                <span class="widget-title">Documents</span>
                <span class="widget-value">${documents.length}</span>
              </div>
              <div class="widget-icon danger"><i class="fas fa-file-invoice"></i></div>
            </div>
          </div>
          ` : ''}

          <!-- Interactive Content Grid -->
          <div class="flex flex-wrap gap-3" style="margin-bottom: 2rem;">
            ${Auth.hasPermission('dashboard.reports') ? `
            <!-- Column 1: Charts & NOCs -->
            <div class="flex-column gap-3" style="flex: 1.2; min-width: 320px;">
              <!-- Student Distribution Custom Chart -->
              <div class="panel" style="margin-bottom: 0;">
                <h3 class="panel-title" style="margin-bottom: 1.5rem;"><i class="fas fa-chart-pie" style="color: var(--primary);"></i> Student Distribution</h3>
                <div class="flex align-center justify-center gap-3 flex-wrap" style="padding: 1rem 0;">
                  <!-- Responsive SVG Donut Chart -->
                  <svg width="180" height="180" viewBox="0 0 42 42" class="donut-chart" style="transform: rotate(-90deg);">
                    <circle class="donut-hole" cx="21" cy="21" r="15.915" fill="var(--surface)"></circle>
                    <circle class="donut-ring" cx="21" cy="21" r="15.915" fill="transparent" stroke="var(--border)" stroke-width="4"></circle>
                    
                    <!-- Segment 1: UG -->
                    <circle class="donut-segment" cx="21" cy="21" r="15.915" fill="transparent" 
                            stroke="var(--primary)" stroke-width="4.2" 
                            stroke-dasharray="${ugPct} ${100 - ugPct}" stroke-dashoffset="0"></circle>
                    <!-- Segment 2: PG -->
                    <circle class="donut-segment" cx="21" cy="21" r="15.915" fill="transparent" 
                            stroke="var(--secondary)" stroke-width="4.2" 
                            stroke-dasharray="${pgPct} ${100 - pgPct}" stroke-dashoffset="${100 - ugPct}"></circle>
                    <!-- Segment 3: PhD -->
                    <circle class="donut-segment" cx="21" cy="21" r="15.915" fill="transparent" 
                            stroke="var(--success)" stroke-width="4.2" 
                            stroke-dasharray="${phdPct} ${100 - phdPct}" stroke-dashoffset="${100 - ugPct - pgPct}"></circle>
                  </svg>
                  
                  <div class="flex-column gap-2" style="font-size: 0.9rem; min-width: 140px;">
                    <div class="flex align-center gap-1">
                      <span style="display: inline-block; width: 12px; height: 12px; border-radius: 50%; background-color: var(--primary);"></span>
                      <span>Undergrad (UG): <strong>${totalUG} (${ugPct}%)</strong></span>
                    </div>
                    <div class="flex align-center gap-1">
                      <span style="display: inline-block; width: 12px; height: 12px; border-radius: 50%; background-color: var(--secondary);"></span>
                      <span>Postgrad (PG): <strong>${totalPG} (${pgPct}%)</strong></span>
                    </div>
                    <div class="flex align-center gap-1">
                      <span style="display: inline-block; width: 12px; height: 12px; border-radius: 50%; background-color: var(--success);"></span>
                      <span>Doctoral (PhD): <strong>${totalPhD} (${phdPct}%)</strong></span>
                    </div>
                  </div>
                </div>
              </div>

              <!-- PhD Status & Archive Counter Panel -->
              <div class="panel" style="margin-bottom: 0; background: var(--surface);">
                <h3 class="panel-title" style="margin-bottom: 1.25rem;"><i class="fas fa-archive" style="color: var(--secondary);"></i> PhD Scholar Status & Archive</h3>
                <div class="flex-column gap-2" style="font-size: 0.9rem;">
                  <div class="flex justify-between align-center" style="padding: 0.5rem 0.75rem; background-color: var(--background); border-radius: var(--radius-sm); border-left: 4px solid var(--success);">
                    <span class="text-muted"><i class="fas fa-user-check" style="width: 16px;"></i> Active Students</span>
                    <strong style="color: var(--success); font-size: 1.1rem;">${activePhdCount}</strong>
                  </div>
                  <div class="flex justify-between align-center" style="padding: 0.5rem 0.75rem; background-color: var(--background); border-radius: var(--radius-sm); border-left: 4px solid var(--primary);">
                    <span class="text-muted"><i class="fas fa-award" style="width: 16px;"></i> Passed Out Students</span>
                    <strong style="color: var(--primary); font-size: 1.1rem;">${passedOutPhdCount}</strong>
                  </div>
                  <div class="flex justify-between align-center" style="padding: 0.5rem 0.75rem; background-color: var(--background); border-radius: var(--radius-sm); border-left: 4px solid var(--warning);">
                    <span class="text-muted"><i class="fas fa-user-minus" style="width: 16px;"></i> Dropped Out Students</span>
                    <strong style="color: var(--warning); font-size: 1.1rem;">${dropoutPhdCount}</strong>
                  </div>
                  <div class="flex justify-between align-center" style="padding: 0.5rem 0.75rem; background-color: var(--background); border-radius: var(--radius-sm); border-left: 4px solid var(--info);">
                    <span class="text-muted"><i class="fas fa-undo" style="width: 16px;"></i> Withdrawn Students</span>
                    <strong style="color: var(--info); font-size: 1.1rem;">${withdrawnPhdCount}</strong>
                  </div>
                  <div class="flex justify-between align-center" style="padding: 0.5rem 0.75rem; background-color: var(--background); border-radius: var(--radius-sm); border-left: 4px solid var(--text-muted);">
                    <span class="text-muted"><i class="fas fa-user-slash" style="width: 16px;"></i> Removed Students</span>
                    <strong style="color: var(--text-muted); font-size: 1.1rem;">${removedPhdCount}</strong>
                  </div>
                  <div class="flex justify-between align-center" style="padding: 0.5rem 0.75rem; background-color: var(--background); border-radius: var(--radius-sm); border-left: 4px solid var(--danger);">
                    <span class="text-muted"><i class="fas fa-ban" style="width: 16px;"></i> Rusticated / Terminated Students</span>
                    <strong style="color: var(--danger); font-size: 1.1rem;">${rusticatedPhdCount}</strong>
                  </div>
                  <div class="flex justify-between align-center" style="padding: 0.5rem 0.75rem; margin-top: 0.5rem; background-color: var(--background); border-radius: var(--radius-sm); border: 1px dashed var(--secondary);">
                    <strong><i class="fas fa-folder-open" style="width: 16px;"></i> Total Archived Students</strong>
                    <strong style="font-size: 1.1rem;">${totalArchivedPhdCount}</strong>
                  </div>
                </div>
              </div>

              <!-- NOC Issued List -->
              <div class="panel" style="margin-bottom: 0;">
                <h3 class="panel-title" style="margin-bottom: 1rem;"><i class="fas fa-file-contract" style="color: var(--success);"></i> Issued NOCs (${nocCount})</h3>
                <div class="table-container" style="max-height: 200px; overflow-y: auto;">
                  <table class="data-table" style="font-size: 0.85rem;">
                    <thead>
                      <tr>
                        <th>Student Name</th>
                        <th>Reg No</th>
                        <th>NOC Number</th>
                        <th>Issue Date</th>
                      </tr>
                    </thead>
                    <tbody>
                      ${students.filter(s => s.nocIssued === 'yes').length === 0 ? `
                        <tr><td colspan="4" class="text-center text-muted">No NOCs issued yet.</td></tr>
                      ` : students.filter(s => s.nocIssued === 'yes').map(s => `
                        <tr>
                          <td class="font-semibold">${s.name}</td>
                          <td><span class="badge badge-info">${s.type}</span> ${s.regNo}</td>
                          <td style="font-family: monospace;">${s.nocNumber}</td>
                          <td>${s.nocIssueDate}</td>
                        </tr>
                      `).join('')}
                    </tbody>
                  </table>
                </div>
              </div>
            </div>
            ` : ''}

            <!-- Column 2: Notices, Tasks & Logs -->
            <div class="flex-column gap-3" style="flex: 1.5; min-width: 320px;">
              <!-- Recent Notices & Deadlines -->
              <div class="panel" style="margin-bottom: 0;">
                <h3 class="panel-title" style="margin-bottom: 1rem;"><i class="fas fa-bullhorn" style="color: var(--secondary);"></i> Department Notices</h3>
                <div class="flex-column gap-2" style="max-height: 240px; overflow-y: auto; padding-right: 0.25rem;">
                  ${notices.length === 0 ? `
                    <p class="text-muted text-center" style="padding: 1rem;">No notices posted recently.</p>
                  ` : notices.map(n => `
                    <div style="background-color: var(--background); border-radius: var(--radius-sm); padding: 1rem; border-left: 4px solid var(--secondary);">
                      <div class="flex justify-between align-center" style="margin-bottom: 0.25rem;">
                        <strong style="font-size: 0.95rem; color: var(--text);">${n.title}</strong>
                        <span class="text-muted" style="font-size: 0.75rem;"><i class="far fa-calendar"></i> ${n.date}</span>
                      </div>
                      <p style="font-size: 0.85rem; color: var(--text-muted); line-height: 1.4;">${n.desc}</p>
                    </div>
                  `).join('')}
                </div>
              </div>

              <!-- Task Calendar & PhD Deadlines -->
              <div class="panel" style="margin-bottom: 0;">
                <div class="flex justify-between align-center" style="margin-bottom: 1rem;">
                  <h3 class="panel-title"><i class="fas fa-calendar-check" style="color: var(--primary);"></i> Action Items & PhD Deadlines</h3>
                  <button id="add-task-btn" class="btn btn-secondary btn-sm ${Auth.hasPermission('edit_students') ? '' : 'd-none'}">
                    <i class="fas fa-plus"></i> Add Item
                  </button>
                </div>
                <div class="flex-column gap-2" style="max-height: 240px; overflow-y: auto;">
                  <!-- PhD Deadlines first -->
                  ${deadlines.map(d => `
                    <div class="flex align-center justify-between" style="padding: 0.75rem; border-radius: var(--radius-sm); border: 1px solid var(--border); background-color: var(--danger-bg); border-left: 4px solid var(--danger);">
                      <div class="flex align-center gap-2">
                        <i class="fas fa-hourglass-half text-danger"></i>
                        <span style="font-size: 0.875rem; font-weight: 600;">PhD Deadline: ${d.title}</span>
                      </div>
                      <span class="badge badge-danger">${d.date}</span>
                    </div>
                  `).join('')}
                  
                  <!-- Action Tasks -->
                  ${tasks.map(t => `
                    <div class="flex align-center justify-between" style="padding: 0.75rem; border-radius: var(--radius-sm); border: 1px solid var(--border); background-color: var(--background);">
                      <div class="flex align-center gap-2">
                        <input type="checkbox" class="task-checkbox" data-id="${t.id}" ${t.status === 'completed' ? 'checked' : ''} ${Auth.hasPermission('edit_students') ? '' : 'disabled'}>
                        <span style="font-size: 0.875rem; text-decoration: ${t.status === 'completed' ? 'line-through' : 'none'};" class="${t.status === 'completed' ? 'text-muted' : ''}">${t.text}</span>
                      </div>
                      <span class="badge badge-info">${t.deadline}</span>
                    </div>
                  `).join('')}

                  ${tasks.length === 0 && deadlines.length === 0 ? `
                    <p class="text-muted text-center" style="padding: 1rem;">No pending tasks or deadlines.</p>
                  ` : ''}
                </div>
              </div>

              ${Auth.hasPermission('admin.logs.view') ? `
                <!-- Recent Activity Logs Widget -->
                <div class="panel" style="margin-bottom: 0;">
                  <h3 class="panel-title" style="margin-bottom: 1rem;"><i class="fas fa-clipboard-list" style="color: var(--info);"></i> Recent Activity Log</h3>
                  <div class="flex-column">
                    ${recentLogs.map(l => `
                      <div class="log-item">
                        <div>
                          <strong>${l.userName}</strong>
                          <span class="text-muted" style="margin: 0 0.25rem;">triggered</span>
                          <span class="badge badge-info" style="font-size: 0.7rem; padding: 0.15rem 0.4rem;">${l.action}</span>
                          <div style="font-size: 0.8rem; margin-top: 0.15rem; color: var(--text-muted);">${l.details}</div>
                        </div>
                        <span class="log-time">${new Date(l.timestamp).toLocaleTimeString()}</span>
                      </div>
                    `).join('')}
                  </div>
                </div>
              ` : ''}
            </div>
          </div>
        `;
      }

      case 'ug_students':
      case 'pg_students': {
        const type = viewName === 'ug_students' ? 'UG' : 'PG';
        const allStudents = await VaultDB.getAll('students');
        const students = allStudents.filter(s => s.type === type);
        const moduleKey = viewName === 'ug_students' ? 'ug_students' : 'pg_students';

        return `
          <div class="panel animate-fade-in">
            <div class="panel-header">
              <div>
                <h3 class="panel-title">${type} Student Management</h3>
                <p class="text-muted" style="font-size: 0.85rem; margin-top: 0.25rem;">Monitor student registration profiles and issue No Objection Certificates (NOCs).</p>
              </div>
              <div class="flex gap-2">
                ${Auth.hasPermission('students.import') ? `
                  <button id="import-excel-btn" class="btn btn-secondary">
                    <i class="fas fa-file-excel" style="color: #107c41;"></i> Excel Import
                  </button>
                ` : ''}
                ${Auth.hasPermission('students.export') ? `
                  <button id="export-excel-btn" class="btn btn-secondary">
                    <i class="fas fa-file-export"></i> Excel Export
                  </button>
                ` : ''}
                ${Auth.hasPermission('students.add') ? `
                  <button id="add-student-btn" class="btn btn-primary">
                    <i class="fas fa-user-plus"></i> Add Student
                  </button>
                ` : ''}
              </div>
            </div>

            <!-- Search, Filters, and Options -->
            <div class="flex justify-between align-center flex-wrap gap-2" style="background-color: var(--background); padding: 1rem; border-radius: var(--radius-md); margin-bottom: 1.5rem;">
              <div class="flex align-center gap-2 flex-wrap">
                <!-- Search filter -->
                <div style="position: relative;">
                  <input type="text" id="student-search-input" class="form-control" placeholder="Search by name, reg, batch..." style="padding-left: 2rem; width: 220px; font-size: 0.9rem;">
                  <i class="fas fa-search" style="position: absolute; left: 0.75rem; top: 50%; transform: translateY(-50%); color: var(--text-muted);"></i>
                </div>
                
                <!-- Batch filter -->
                <select id="filter-batch" class="form-control" style="width: 140px; padding: 0.4rem 0.75rem; font-size: 0.9rem;">
                  <option value="">All Batches</option>
                  ${[...new Set(students.map(s => s.batch))].map(b => `<option value="${b}">${b}</option>`).join('')}
                </select>

                <!-- Program filter -->
                <select id="filter-programme" class="form-control" style="width: 160px; padding: 0.4rem 0.75rem; font-size: 0.9rem;">
                  <option value="">All Programmes</option>
                  ${[...new Set(students.map(s => s.programme))].map(p => `<option value="${p}">${p}</option>`).join('')}
                </select>

                <!-- NOC filter -->
                <select id="filter-noc" class="form-control" style="width: 140px; padding: 0.4rem 0.75rem; font-size: 0.9rem;">
                  <option value="">All NOC Status</option>
                  <option value="yes">NOC Issued</option>
                  <option value="no">NOC Not Issued</option>
                </select>
              </div>
              
              <div style="font-size: 0.85rem; color: var(--text-muted);" id="table-count-label">
                Showing ${students.length} students
              </div>
            </div>

            <!-- Student Grid Table -->
            <div class="table-container">
              <table class="data-table" id="students-table">
                <thead>
                  <tr>
                    <th>Registration No.</th>
                    ${type === 'UG' ? '<th>Roll Number</th>' : ''}
                    <th>Student Name</th>
                    <th>Programme</th>
                    <th>Semester</th>
                    <th>Batch</th>
                    <th>NOC Status</th>
                    <th>Status</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody id="student-table-body">
                  ${this.renderStudentRows(students, type)}
                </tbody>
              </table>
            </div>
          </div>
        `;
      }

      case 'phd_students': {
        const allStudents = await VaultDB.getAll('students');
        const phdStudents = allStudents.filter(s => s.type === 'PhD');
        
        // Sort by seniority based on Registration Number (alphanumeric ascending order)
        phdStudents.sort((a, b) => {
          return (a.regNo || '').localeCompare(b.regNo || '', undefined, { numeric: true, sensitivity: 'base' });
        });
        
        return `
          <div class="panel animate-fade-in">
            <div class="panel-header">
              <div>
                <h3 class="panel-title">PhD Scholar Management</h3>
                <p class="text-muted" style="font-size: 0.85rem; margin-top: 0.25rem;">Comprehensive registration profiles, supervisors, RAC panels, coursework milestones, and folder archives.</p>
              </div>
              <div class="flex gap-2">
                ${Auth.hasPermission('templates.view') ? `
                  <button id="phd-templates-nav-btn" class="btn btn-secondary">
                    <i class="fas fa-file-contract"></i> Document Templates
                  </button>
                ` : ''}
                ${Auth.hasPermission('phd.docs.upload') ? `
                  <button id="phd-smart-upload-btn" class="btn btn-secondary" style="background: linear-gradient(135deg, rgba(46, 211, 183, 0.15), rgba(26, 186, 255, 0.15)); border: 1.5px solid var(--primary); color: var(--primary); font-weight: 600;">
                    <i class="fas fa-wand-magic-sparkles"></i> Smart Document Ingest
                  </button>
                  <button id="phd-bulk-upload-btn" class="btn btn-secondary" style="background: linear-gradient(135deg, rgba(147, 51, 234, 0.15), rgba(79, 70, 229, 0.15)); border: 1.5px solid #9333ea; color: #9333ea; font-weight: 600;">
                    <i class="fas fa-layer-group"></i> Bulk Document Upload
                  </button>
                ` : ''}
                ${Auth.hasPermission('students.import') || Auth.hasPermission('phd.add') ? `
                  <button id="import-excel-btn" class="btn btn-secondary">
                    <i class="fas fa-file-excel" style="color: #107c41;"></i> Excel Import
                  </button>
                ` : ''}
                ${Auth.hasPermission('phd.export') ? `
                  <button id="export-excel-btn" class="btn btn-secondary">
                    <i class="fas fa-file-export"></i> Excel Export
                  </button>
                ` : ''}
                ${Auth.hasPermission('phd.add') ? `
                  <button id="add-phd-btn" class="btn btn-primary">
                    <i class="fas fa-user-plus"></i> Add PhD Scholar
                  </button>
                ` : ''}
              </div>
            </div>

            <!-- PhD Scholar View Tabs: Present Students vs Pass-Out Students -->
            <div class="flex gap-2" style="border-bottom: 1px solid var(--border); margin-bottom: 1.5rem; width: 100%;">
              <button class="phd-section-tab active" id="phd-tab-active" style="padding: 0.75rem 1.5rem; border: none; background: none; font-family: inherit; font-size: 0.95rem; font-weight: 600; cursor: pointer; border-bottom: 2px solid var(--primary); color: var(--primary); outline: none;">
                <i class="fas fa-user-graduate"></i> Present Students
              </button>
              <button class="phd-section-tab" id="phd-tab-past" style="padding: 0.75rem 1.5rem; border: none; background: none; font-family: inherit; font-size: 0.95rem; font-weight: 600; cursor: pointer; border-bottom: 2px solid transparent; color: var(--text-muted); outline: none;">
                <i class="fas fa-award"></i> Pass-Out Students
              </button>
            </div>

            <!-- Search, Filters -->
            <div class="flex justify-between align-center flex-wrap gap-2" style="background-color: var(--background); padding: 1rem; border-radius: var(--radius-md); margin-bottom: 1.5rem;">
              <div class="flex align-center gap-2 flex-wrap" style="flex: 1; min-width: 280px;">
                <div style="position: relative; flex: 1; max-width: 300px;">
                  <input type="text" id="phd-search-input" class="form-control" placeholder="Search name, reg, supervisor, specialization..." style="padding-left: 2rem; font-size: 0.9rem;">
                  <i class="fas fa-search" style="position: absolute; left: 0.75rem; top: 50%; transform: translateY(-50%); color: var(--text-muted);"></i>
                </div>
                
                <select id="filter-phd-status" class="form-control" style="width: 180px; padding: 0.4rem 0.75rem; font-size: 0.9rem; display: none;">
                  <option value="">All Past Statuses</option>
                  <option value="passed_out">Passed Out / Graduated</option>
                  <option value="dropout">Dropped Out</option>
                  <option value="withdrawn">Withdrawn</option>
                  <option value="removed">Removed</option>
                  <option value="rusticated">Rusticated / Terminated</option>
                </select>

                <select id="filter-phd-admission-year" class="form-control" style="width: 150px; padding: 0.4rem 0.75rem; font-size: 0.9rem; display: none;">
                  <option value="">Admission Year</option>
                </select>

                <select id="filter-phd-exit-year" class="form-control" style="width: 150px; padding: 0.4rem 0.75rem; font-size: 0.9rem; display: none;">
                  <option value="">Exit/Grad Year</option>
                </select>

                <div class="flex border rounded overflow-hidden" style="background-color: var(--surface); border-color: var(--border);">
                  <button id="view-mode-grid-btn" class="btn btn-secondary" style="border: none; border-radius: 0; padding: 0.4rem 0.75rem; font-size: 0.85rem; margin: 0; box-shadow: none;">
                    <i class="fas fa-th"></i> List
                  </button>
                  <button id="view-mode-table-btn" class="btn btn-secondary" style="border: none; border-radius: 0; padding: 0.4rem 0.75rem; font-size: 0.85rem; margin: 0; box-shadow: none;">
                    <i class="fas fa-list"></i> Table
                  </button>
                </div>
              </div>
              
              <div style="font-size: 0.85rem; color: var(--text-muted);" id="phd-table-count-label">
                Showing 0 scholars
              </div>
            </div>

            <!-- Results Container -->
            <div id="phd-view-container" class="min-width-0"></div>
          </div>
        `;
      }

      case 'phd_profile_detail': {
        const regNo = appController.selectedPhdRegNo;
        const p = await VaultDB.get('students', regNo);
        if (!p) {
          return `<div class="panel text-center"><h3>Scholar not found</h3></div>`;
        }

        // Active tab check
        let activeTab = appController.activePhdTab || 'profile';
        if (activeTab === 'rac' && !Auth.hasPermission('phd.supervisor.view')) activeTab = 'profile';
        if (activeTab === 'progress' && !Auth.hasPermission('phd.progress.view')) activeTab = 'profile';
        if (activeTab === 'vault' && !Auth.hasPermission('phd.vault.view')) activeTab = 'profile';

        return `
          <div class="flex align-center justify-between" style="margin-bottom: 1.5rem;">
            <button id="back-to-phd-list" class="btn btn-secondary btn-sm">
              <i class="fas fa-arrow-left"></i> Back to Scholar List
            </button>
            <div class="flex gap-2 align-center">
              ${Auth.hasPermission('phd.docs.upload') ? `
                <button id="profile-smart-upload-btn" class="btn btn-secondary btn-sm" style="background: linear-gradient(135deg, rgba(46, 211, 183, 0.15), rgba(26, 186, 255, 0.15)); border: 1.5px solid var(--primary); color: var(--primary); font-weight: 600;">
                  <i class="fas fa-wand-magic-sparkles"></i> Auto-Ingest Document
                </button>
                <button id="profile-bulk-upload-btn" class="btn btn-secondary btn-sm" style="background: linear-gradient(135deg, rgba(147, 51, 234, 0.15), rgba(79, 70, 229, 0.15)); border: 1.5px solid #9333ea; color: #9333ea; font-weight: 600;">
                  <i class="fas fa-layer-group"></i> Bulk Upload
                </button>
              ` : ''}
              <span class="badge badge-info" style="font-size: 0.85rem; padding: 0.5rem 1rem;">PhD Candidate File</span>
            </div>
          </div>

          <div class="panel animate-fade-in" style="border-top: 4px solid var(--primary);">
            <div class="flex align-center justify-between gap-3 flex-wrap" style="border-bottom: 1px solid var(--border); padding-bottom: 1.5rem;">
              <div class="flex align-center gap-3 flex-wrap">
                <div class="user-avatar" style="width: 70px; height: 70px; font-size: 2rem; border-radius: var(--radius-md);">${p.name.split(' ').map(n=>n[0]).join('').toUpperCase()}</div>
                <div>
                  <div class="flex align-center gap-2 flex-wrap">
                    <h2 style="font-weight: 800; font-size: 1.5rem; margin: 0;">${p.name}</h2>
                    ${(p.status === 'completed' || p.status === 'passed_out') ? `
                      <span class="badge badge-success" style="font-size: 0.8rem; padding: 0.25rem 0.6rem;"><i class="fas fa-graduation-cap"></i> Pass-Out Scholar</span>
                    ` : `
                      <span class="badge badge-primary" style="font-size: 0.8rem; padding: 0.25rem 0.6rem;"><i class="fas fa-user-check"></i> Present Student</span>
                    `}
                    ${p.designation ? `<span class="badge badge-info" style="font-size: 0.8rem; padding: 0.25rem 0.6rem;">${p.designation}</span>` : ''}
                  </div>
                  <div style="font-size: 0.9rem; color: var(--text-muted); margin-top: 0.4rem; display: flex; flex-wrap: wrap; gap: 1rem; line-height: 1.4;">
                    ${p.regNo ? `<div><span class="text-muted">Reg No:</span> <strong style="font-family: monospace; color: var(--text);">${p.regNo}</strong></div>` : ''}
                    ${(p.courseName || p.programme) ? `<div><span class="text-muted">Course:</span> <strong style="color: var(--text);">${p.courseName || p.programme}</strong></div>` : ''}
                    ${p.specialization ? `<div><span class="text-muted">Specialization:</span> <strong style="color: var(--text);">${p.specialization}</strong></div>` : ''}
                    ${(p.admissionYear || p.batch || p.admissionDate) ? `<div><span class="text-muted">Admission Year:</span> <strong style="color: var(--text);">${p.admissionYear || p.batch || p.admissionDate.substring(0, 4)}</strong></div>` : ''}
                    ${Auth.hasPermission('phd.supervisor.view') && (p.supervisor || p.racSupervisor) ? `<div><span class="text-muted">Supervisor:</span> <strong style="color: var(--primary);">${p.supervisor || p.racSupervisor}</strong></div>` : ''}
                  </div>
                </div>
              </div>

              <!-- Pass-Out Management Action -->
              <div class="flex align-center gap-2">
                ${Auth.hasPermission('phd.edit') ? `
                  ${(p.status === 'completed' || p.status === 'passed_out') ? `
                    <button id="revert-passout-btn" class="btn btn-outline-secondary btn-sm" style="font-weight: 600;">
                      <i class="fas fa-rotate-left"></i> Revert to Present Students
                    </button>
                  ` : `
                    <button id="graduate-passout-btn" class="btn btn-outline-success btn-sm" style="font-weight: 600; border-color: #10b981; color: #10b981;">
                      <i class="fas fa-graduation-cap"></i> Move to Pass-Out List
                    </button>
                  `}
                ` : ''}
              </div>
            </div>

            <!-- Profile Nav Tabs -->
            <div class="flex gap-1 flex-wrap" style="margin: 1.5rem 0; border-bottom: 2px solid var(--border); padding-bottom: 0.5rem;">
              <button class="btn btn-secondary btn-sm phd-tab-nav ${activeTab === 'profile' ? 'btn-primary' : ''}" data-tab="profile">
                <i class="fas fa-user-circle"></i> Info & Supervisor
              </button>
              ${Auth.hasPermission('phd.supervisor.view') ? `
                <button class="btn btn-secondary btn-sm phd-tab-nav ${activeTab === 'rac' ? 'btn-primary' : ''}" data-tab="rac">
                  <i class="fas fa-users-class"></i> RGC Committee
                </button>
              ` : ''}
              <button class="btn btn-secondary btn-sm phd-tab-nav ${activeTab === 'dates' ? 'btn-primary' : ''}" data-tab="dates">
                <i class="fas fa-calendar-alt"></i> Timeline & Exams
              </button>
              ${Auth.hasPermission('phd.progress.view') ? `
                <button class="btn btn-secondary btn-sm phd-tab-nav ${activeTab === 'progress' ? 'btn-primary' : ''}" data-tab="progress">
                  <i class="fas fa-chart-line-up"></i> Progress Reports (${p.progressReports ? p.progressReports.length : 0})
                </button>
              ` : ''}
              ${Auth.hasPermission('phd.vault.view') ? `
                <button class="btn btn-secondary btn-sm phd-tab-nav ${activeTab === 'vault' ? 'btn-primary' : ''}" data-tab="vault">
                  <i class="fas fa-vault"></i> Student Vault
                </button>
              ` : ''}
            </div>

            <!-- Tab Content Mounts -->
            <div id="phd-tab-content">
              ${this.renderPhdTab(p, activeTab)}
            </div>
          </div>
        `;
      }

      case 'faculty': {
        const session = Auth.getCurrentSession();
        const isFacultyRole = session?.role === 'faculty';
        return `
          <div class="panel animate-fade-in">
            <div class="panel-header">
              <div>
                <h3 class="panel-title">${isFacultyRole ? 'My Faculty Profile & Assigned Students' : 'Faculty Directory'}</h3>
                <p class="text-muted" style="font-size: 0.85rem; margin-top: 0.25rem;">
                  ${isFacultyRole
                    ? 'View your faculty profile, verified supervision counts, and authorized assigned students.'
                    : 'Monitor faculty credentials, specialization profiles, verified student counts, and academic mappings.'}
                </p>
              </div>
              <div class="flex gap-2">
                ${Auth.hasPermission('faculty.import') ? `
                  <button id="import-excel-btn" class="btn btn-secondary">
                    <i class="fas fa-file-excel" style="color: #107c41;"></i> Excel Import
                  </button>
                ` : ''}
                ${Auth.hasPermission('faculty.export') ? `
                  <button id="export-excel-btn" class="btn btn-secondary">
                    <i class="fas fa-file-export"></i> Excel Export
                  </button>
                ` : ''}
                ${Auth.hasPermission('faculty.add') ? `
                  <button id="add-faculty-btn" class="btn btn-primary">
                    <i class="fas fa-plus"></i> Add Faculty
                  </button>
                ` : ''}
              </div>
            </div>

            <!-- Search, Filters -->
            <div class="flex justify-between align-center flex-wrap gap-2" style="background-color: var(--background); padding: 1rem; border-radius: var(--radius-md); margin-bottom: 1.5rem;">
              <div class="flex align-center gap-2 flex-wrap" style="flex: 1; min-width: 280px;">
                <div style="position: relative; flex: 1; max-width: 300px;">
                  <input type="text" id="faculty-search-input" class="form-control" placeholder="Search by name, ID, spec, email..." style="padding-left: 2rem; font-size: 0.9rem;">
                  <i class="fas fa-search" style="position: absolute; left: 0.75rem; top: 50%; transform: translateY(-50%); color: var(--text-muted);"></i>
                </div>
                
                <select id="filter-faculty-type" class="form-control" style="width: 160px; padding: 0.4rem 0.75rem; font-size: 0.9rem;">
                  <option value="">All Faculty Types</option>
                  <option value="CSE">CSE</option>
                  <option value="Mathematics">Mathematics</option>
                </select>

                <div class="flex border rounded overflow-hidden" style="background-color: var(--surface); border-color: var(--border);">
                  <button id="view-mode-grid-btn" class="btn btn-secondary" style="border: none; border-radius: 0; padding: 0.4rem 0.75rem; font-size: 0.85rem; margin: 0; box-shadow: none;">
                    <i class="fas fa-th"></i> Grid
                  </button>
                  <button id="view-mode-table-btn" class="btn btn-secondary" style="border: none; border-radius: 0; padding: 0.4rem 0.75rem; font-size: 0.85rem; margin: 0; box-shadow: none;">
                    <i class="fas fa-list"></i> Table
                  </button>
                </div>
              </div>
              <div style="font-size: 0.85rem; color: var(--text-muted);" id="faculty-count-label">
                Loading faculty directory...
              </div>
            </div>

            <!-- Results Container -->
            <div id="faculty-view-container" class="min-width-0"></div>
          </div>
        `;
      }

      case 'staff': {
        const staff = await VaultDB.getAll('staff');
        return `
          <div class="panel animate-fade-in">
            <div class="panel-header">
              <div>
                <h3 class="panel-title">Staff Directory</h3>
                <p class="text-muted" style="font-size: 0.85rem; margin-top: 0.25rem;">Maintain department office administrative records, designations, and document archives.</p>
              </div>
              <div class="flex gap-2">
                ${Auth.hasPermission('staff.import') ? `
                  <button id="import-excel-btn" class="btn btn-secondary">
                    <i class="fas fa-file-excel" style="color: #107c41;"></i> Excel Import
                  </button>
                ` : ''}
                ${Auth.hasPermission('staff.export') ? `
                  <button id="export-excel-btn" class="btn btn-secondary">
                    <i class="fas fa-file-export"></i> Excel Export
                  </button>
                ` : ''}
                ${Auth.hasPermission('staff.add') ? `
                  <button id="add-staff-btn" class="btn btn-primary">
                    <i class="fas fa-plus"></i> Add Staff Member
                  </button>
                ` : ''}
              </div>
            </div>

            <!-- Search, Filters -->
            <div class="flex justify-between align-center flex-wrap gap-2" style="background-color: var(--background); padding: 1rem; border-radius: var(--radius-md); margin-bottom: 1.5rem;">
              <div class="flex align-center gap-2 flex-wrap" style="flex: 1; min-width: 280px;">
                <div style="position: relative; flex: 1; max-width: 300px;">
                  <input type="text" id="staff-search-input" class="form-control" placeholder="Search name, designation, email..." style="padding-left: 2rem; font-size: 0.9rem;">
                  <i class="fas fa-search" style="position: absolute; left: 0.75rem; top: 50%; transform: translateY(-50%); color: var(--text-muted);"></i>
                </div>
                <div class="flex border rounded overflow-hidden" style="background-color: var(--surface); border-color: var(--border);">
                  <button id="view-mode-grid-btn" class="btn btn-secondary" style="border: none; border-radius: 0; padding: 0.4rem 0.75rem; font-size: 0.85rem; margin: 0; box-shadow: none;">
                    <i class="fas fa-th"></i> Grid
                  </button>
                  <button id="view-mode-table-btn" class="btn btn-secondary" style="border: none; border-radius: 0; padding: 0.4rem 0.75rem; font-size: 0.85rem; margin: 0; box-shadow: none;">
                    <i class="fas fa-list"></i> Table
                  </button>
                </div>
              </div>
              <div style="font-size: 0.85rem; color: var(--text-muted);" id="staff-count-label">
                Showing ${staff.length} staff members
              </div>
            </div>

            <!-- Results Container -->
            <div id="staff-view-container" class="min-width-0"></div>
          </div>
        `;
      }

      case 'documents': {
        const docs = await VaultDB.getAll('documents');
        const deptDocs = docs.filter(d => !d.studentRegNo && !d.facultyId && !d.staffId && d.category !== 'Generated');
        const activeCategory = appController.activeDocCategory || 'All';
        
        const categories = ['All', 'Circulars', 'Office Orders', 'Notices', 'Official Letters', 'Others'];

        return `
          <div class="panel animate-fade-in">
            <div class="panel-header">
              <div>
                <h3 class="panel-title">Department Document Repository</h3>
                <p class="text-muted" style="font-size: 0.85rem; margin-top: 0.25rem;">Digitally archive official letters, circulars, meeting minutes, and office orders with secure versioning.</p>
              </div>
              ${Auth.hasPermission('vault.upload') ? `
                <button id="upload-dept-doc-btn" class="btn btn-primary">
                  <i class="fas fa-cloud-upload-alt"></i> Upload Document
                </button>
              ` : ''}
            </div>

            <!-- Categories Tabs -->
            <div class="flex gap-1 flex-wrap" style="border-bottom: 2px solid var(--border); padding-bottom: 0.75rem; margin-bottom: 1.5rem;">
              ${categories.map(c => `
                <button class="btn btn-secondary btn-sm category-tab-btn ${activeCategory === c ? 'btn-primary' : ''}" data-cat="${c}">
                  ${c}
                </button>
              `).join('')}
            </div>

            <!-- Search and drag-drop upload visual indicator -->
            <div class="flex justify-between align-center flex-wrap gap-2" style="background-color: var(--background); padding: 1rem; border-radius: var(--radius-md); margin-bottom: 1.5rem;">
              <div style="position: relative; width: 300px;">
                <input type="text" id="doc-search-input" class="form-control" placeholder="Search by name, uploaded by..." style="padding-left: 2rem; font-size: 0.9rem;">
                <i class="fas fa-search" style="position: absolute; left: 0.75rem; top: 50%; transform: translateY(-50%); color: var(--text-muted);"></i>
              </div>
              <div style="font-size: 0.85rem; color: var(--text-muted);" id="doc-count-label">
                Showing ${deptDocs.length} files
              </div>
            </div>

            <div class="table-container">
              <table class="data-table">
                <thead>
                  <tr>
                    <th>Document Name</th>
                    <th>Category</th>
                    <th>Description</th>
                    <th>Uploaded By</th>
                    <th>Date Uploaded</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody id="docs-table-body">
                  ${this.renderDocRows(deptDocs, activeCategory)}
                </tbody>
              </table>
            </div>
          </div>
        `;
      }

      case 'templates': {
        const templates = await VaultDB.getAll('templates');
        
        const DOCUMENT_TYPES = [
          { key: 'character', name: 'Character Certificate', icon: 'fa-certificate', desc: 'Certify character conduct and moral standing.' },
          { key: 'bonafide', name: 'Bonafide Certificate', icon: 'fa-user-check', desc: 'Proof of active student status in school.' },
          { key: 'noc', name: 'NOC', icon: 'fa-ban', desc: 'No objection for internship or external collaboration.' },
          { key: 'recommendation_letter', name: 'Recommendation Letter', icon: 'fa-envelope-open-text', desc: 'General reference or academic recommendation.' },
          { key: 'lor', name: 'Letter of Recommendation (LOR)', icon: 'fa-file-signature', desc: 'Official recommendation letter for higher studies.' },
          { key: 'internship', name: 'Internship Certificate', icon: 'fa-award', desc: 'Certify completion of industry internship.' },
          { key: 'training', name: 'Training Certificate', icon: 'fa-graduation-cap', desc: 'Certify completion of short term academic training.' },
          { key: 'experience', name: 'Experience Certificate', icon: 'fa-history', desc: 'Certify research or teaching experience.' },
          { key: 'offer_letter', name: 'Offer Letter', icon: 'fa-envelope', desc: 'Offer admission or academic placement.' },
          { key: 'appointment_letter', name: 'Appointment Letter', icon: 'fa-briefcase', desc: 'Official appointment for research staff / fellows.' },
          { key: 'relieving_letter', name: 'Relieving Letter', icon: 'fa-sign-out-alt', desc: 'Relieve staff or scholars from current duties.' },
          { key: 'joining_letter', name: 'Joining Letter', icon: 'fa-sign-in-alt', desc: 'Report joining of duty or fellowship.' },
          { key: 'id_card', name: 'Identity Card', icon: 'fa-id-card', desc: 'Official school identity card generation.' },
          { key: 'fee_certificate', name: 'Fee Certificate', icon: 'fa-receipt', desc: 'Certify tuition fee structure and payments.' },
          { key: 'migration', name: 'Migration Certificate', icon: 'fa-exchange-alt', desc: 'Allow migration to other universities.' },
          { key: 'provisional_certificate', name: 'Provisional Certificate', icon: 'fa-stamp', desc: 'Provisional degree certification.' },
          { key: 'degree_certificate', name: 'Degree Certificate', icon: 'fa-scroll', desc: 'Final degree certificate.' },
          { key: 'transcript', name: 'Transcript', icon: 'fa-file-invoice', desc: 'Official academic marks transcript.' },
          { key: 'hall_ticket', name: 'Hall Ticket / Admit Card', icon: 'fa-ticket-alt', desc: 'Entrance/semester exam admit card.' },
          { key: 'synopsis_viva', name: 'Synopsis Viva Notice', icon: 'fa-users', desc: 'PhD synopsis viva-voce examination notice.' },
          { key: 'thesis_viva', name: 'Thesis Viva Notice', icon: 'fa-user-graduate', desc: 'PhD final thesis defense notice.' },
          { key: 'seminar_notice', name: 'Seminar Notice', icon: 'fa-microphone', desc: 'Notice for school seminars and research talks.' },
          { key: 'workshop_notice', name: 'Workshop Notice', icon: 'fa-tools', desc: 'Notice for coding bootcamps and workshops.' },
          { key: 'meeting_notice', name: 'Meeting Notice', icon: 'fa-handshake', desc: 'DRC / DRC meeting notice.' },
          { key: 'circular', name: 'Circular', icon: 'fa-envelope-open', desc: 'General circulars for school faculty and students.' },
          { key: 'office_order', name: 'Office Order', icon: 'fa-gavel', desc: 'Official order issued by school authority.' },
          { key: 'memorandum', name: 'Memorandum', icon: 'fa-sticky-note', desc: 'Official internal school memorandum.' },
          { key: 'custom_document', name: 'Any Custom Document', icon: 'fa-folder-plus', desc: 'Create and generate any custom formats.' }
        ];

        return `
          <div class="panel animate-fade-in">
            <div class="flex align-center justify-between flex-wrap gap-2" style="margin-bottom: 1.5rem; border-bottom: 1px solid var(--border); padding-bottom: 1rem;">
              <div>
                <h3 class="panel-title"><i class="fas fa-file-contract" style="color: var(--primary);"></i> Document Templates Hub</h3>
                <p class="text-muted" style="font-size: 0.85rem; margin-top: 0.25rem;">Select a document type to upload templates, manage versions, and generate official student records.</p>
              </div>
              <div class="flex align-center gap-2">
                <div style="position: relative; max-width: 250px;">
                  <input type="text" id="doc-type-search" class="form-control form-control-sm" placeholder="Search document types..." style="padding-left: 2rem; font-size: 0.85rem;">
                  <i class="fas fa-search" style="position: absolute; left: 0.75rem; top: 50%; transform: translateY(-50%); color: var(--text-muted); font-size: 0.8rem;"></i>
                </div>
              </div>
            </div>

            <!-- Dashboard Cards Grid -->
            <div class="dashboard-grid" style="grid-template-columns: repeat(auto-fill, minmax(280px, 1fr)); gap: 1.25rem; display: grid;">
              ${DOCUMENT_TYPES.map(doc => {
                const typeTemplates = templates.filter(t => t.category === doc.key);
                const count = typeTemplates.length;
                const defaultT = typeTemplates.find(t => t.isDefault) || typeTemplates[0];
                return `
                  <div class="card doc-type-card animate-fade-in" data-key="${doc.key}" style="background-color: var(--surface); border: 1px solid var(--border); border-radius: var(--radius-md); padding: 1.25rem; cursor: pointer; transition: all 0.2s ease; display: flex; flex-direction: column; justify-content: space-between; min-height: 150px; position: relative;">
                    <div style="display: flex; gap: 0.75rem; align-items: flex-start;">
                      <div class="flex align-center justify-center" style="width: 42px; height: 42px; background-color: var(--primary-light, rgba(30, 58, 138, 0.08)); color: var(--primary); border-radius: var(--radius-sm); font-size: 1.25rem; flex-shrink: 0;">
                        <i class="fas ${doc.icon}"></i>
                      </div>
                      <div>
                        <h4 class="font-bold doc-card-title" style="font-size: 0.95rem; color: var(--text); line-height: 1.2;">${doc.name}</h4>
                        <p class="text-muted" style="font-size: 0.75rem; margin-top: 0.25rem; line-height: 1.3;">${doc.desc}</p>
                      </div>
                    </div>
                    
                    <div style="margin-top: 1rem; border-top: 1px solid var(--border); padding-top: 0.75rem; display: flex; justify-content: space-between; align-items: center; font-size: 0.8rem;">
                      <span class="text-muted">
                        <i class="fas fa-file-invoice"></i> ${count} ${count === 1 ? 'template' : 'templates'}
                      </span>
                      ${defaultT ? `
                        <span class="badge badge-success" style="font-size: 0.7rem; max-width: 140px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">
                          Default: ${defaultT.name}
                        </span>
                      ` : `
                        <span class="text-muted" style="font-size: 0.75rem; font-style: italic;">No template</span>
                      `}
                    </div>
                  </div>
                `;
              }).join('')}
            </div>
          </div>
        `;
      }

      case 'templates_detail': {
        const docType = appController.selectedDocType || 'character';
        const templates = await VaultDB.getAll('templates');
        const typeTemplates = templates.filter(t => t.category === docType);

        const allStudents = await VaultDB.getAll('students');
        // Sort alphabetically by name
        allStudents.sort((a, b) => (a.name || '').localeCompare(b.name || '', undefined, { numeric: true, sensitivity: 'base' }));

        const allDocs = await VaultDB.getAll('documents');
        const historyDocs = allDocs.filter(d => d.docType === docType || (d.name && d.name.startsWith(docType.toUpperCase() + ':')));
        historyDocs.sort((a, b) => new Date(b.uploadDate) - new Date(a.uploadDate));

        const docNames = {
          character: 'Character Certificate',
          bonafide: 'Bonafide Certificate',
          noc: 'NOC',
          recommendation_letter: 'Recommendation Letter',
          lor: 'Letter of Recommendation (LOR)',
          internship: 'Internship Certificate',
          training: 'Training Certificate',
          experience: 'Experience Certificate',
          offer_letter: 'Offer Letter',
          appointment_letter: 'Appointment Letter',
          relieving_letter: 'Relieving Letter',
          joining_letter: 'Joining Letter',
          id_card: 'Identity Card',
          fee_certificate: 'Fee Certificate',
          migration: 'Migration Certificate',
          provisional_certificate: 'Provisional Certificate',
          degree_certificate: 'Degree Certificate',
          transcript: 'Transcript',
          hall_ticket: 'Hall Ticket / Admit Card',
          synopsis_viva: 'Synopsis Viva Notice',
          thesis_viva: 'Thesis Viva Notice',
          seminar_notice: 'Seminar Notice',
          workshop_notice: 'Workshop Notice',
          meeting_notice: 'Meeting Notice',
          circular: 'Circular',
          office_order: 'Office Order',
          memorandum: 'Memorandum',
          custom_document: 'Custom Document'
        };
        const docName = docNames[docType] || 'Document Manager';

        return `
          <div class="panel animate-fade-in">
            <!-- Header section -->
            <div class="flex align-center justify-between flex-wrap gap-2" style="margin-bottom: 1.5rem; border-bottom: 1px solid var(--border); padding-bottom: 1rem;">
              <div style="display: flex; gap: 0.75rem; align-items: center;">
                <button onclick="app.navigateTo('templates')" class="btn btn-secondary btn-sm" style="padding: 0.4rem 0.6rem;">
                  <i class="fas fa-arrow-left"></i>
                </button>
                <div>
                  <h3 class="panel-title">${docName} Management</h3>
                  <p class="text-muted" style="font-size: 0.85rem; margin-top: 0.25rem;">Configure templates, define fields, and generate certificates or notices for students.</p>
                </div>
              </div>
            </div>

            <!-- Tab Headers -->
            <div class="flex border-bottom" style="margin-bottom: 1.5rem; border-color: var(--border);">
              <button class="tab-btn active" data-tab="generate" style="padding: 0.75rem 1.5rem; border: none; background: none; font-family: inherit; font-size: 0.95rem; font-weight: 600; cursor: pointer; border-bottom: 2px solid var(--primary); color: var(--primary);">
                <i class="fas fa-wand-magic-sparkles"></i> Generate Document
              </button>
              <button class="tab-btn" data-tab="templates-manage" style="padding: 0.75rem 1.5rem; border: none; background: none; font-family: inherit; font-size: 0.95rem; font-weight: 600; cursor: pointer; border-bottom: 2px solid transparent; color: var(--text-muted);">
                <i class="fas fa-cog"></i> Template Management
              </button>
              <button class="tab-btn" data-tab="history" style="padding: 0.75rem 1.5rem; border: none; background: none; font-family: inherit; font-size: 0.95rem; font-weight: 600; cursor: pointer; border-bottom: 2px solid transparent; color: var(--text-muted);">
                <i class="fas fa-history"></i> Generation History
              </button>
            </div>

            <!-- Tab Contents -->
            <div id="tab-contents-container">
              <!-- Tab 1: Generate Document -->
              <div class="tab-pane active" id="tab-generate">
                <!-- Single Student / Batch Switcher -->
                <div class="flex gap-2" style="background-color: var(--background); padding: 0.5rem; border-radius: var(--radius-md); width: fit-content; margin-bottom: 1.5rem; border: 1px solid var(--border);">
                  <button id="gen-mode-single-btn" class="btn btn-primary btn-sm" style="box-shadow: none;">Single Student</button>
                  <button id="gen-mode-batch-btn" class="btn btn-secondary btn-sm" style="box-shadow: none;">Batch Generation</button>
                </div>

                <!-- Single Mode Pane -->
                <div id="pane-single-student">
                  <div class="dashboard-grid" style="grid-template-columns: repeat(auto-fit, minmax(350px, 1fr)); gap: 1.5rem; display: grid;">
                    <!-- Left: Input fields -->
                    <div class="flex-column gap-3" style="background-color: var(--background); padding: 1.5rem; border-radius: var(--radius-md); border: 1px solid var(--border);">
                      <h4 class="font-bold" style="font-size: 0.95rem; border-bottom: 1px solid var(--border); padding-bottom: 0.5rem; color: var(--primary);">1. Data Entry & Placeholders</h4>
                      
                      <!-- Auto fetch / Manual toggler -->
                      <div style="display: flex; gap: 0.5rem; margin-bottom: 0.5rem;">
                        <button id="entry-auto-btn" class="btn btn-primary btn-sm" style="flex: 1; font-size: 0.8rem; padding: 0.35rem;">Option A – Auto Fetch</button>
                        <button id="entry-manual-btn" class="btn btn-secondary btn-sm" style="flex: 1; font-size: 0.8rem; padding: 0.35rem;">Option B – Manual Entry</button>
                      </div>

                      <!-- Choose template dropdown -->
                      <div class="form-group">
                        <label class="form-label" style="font-size: 0.8rem; font-weight: 600;">Choose Master Template</label>
                        <select id="gen-active-template-select" class="form-control" style="font-size: 0.85rem; padding: 0.4rem 0.5rem;">
                          <option value="system">-- System Predefined Layout (HTML) --</option>
                          ${typeTemplates.map(t => `<option value="${t.templateId}" ${t.isDefault ? 'selected' : ''}>${t.name} (v${t.currentVersion})</option>`).join('')}
                        </select>
                      </div>

                      <!-- Auto Fetch search box -->
                      <div class="form-group" id="auto-fetch-select-group">
                        <label class="form-label" style="font-size: 0.8rem; font-weight: 600;">Search Student from Database</label>
                        <select id="gen-active-student-select" class="form-control" style="font-size: 0.85rem; padding: 0.4rem 0.5rem;">
                          <option value="">-- Select Student --</option>
                          ${allStudents.map(s => `<option value="${s.regNo}">${s.name} (${s.regNo} - ${s.type || 'Student'})</option>`).join('')}
                        </select>
                      </div>

                      <!-- Form Fields Grid -->
                      <div id="dynamic-generation-form-fields" style="display: grid; grid-template-columns: 1fr 1fr; gap: 0.75rem; max-height: 400px; overflow-y: auto; padding-right: 0.25rem;">
                        <!-- Populate fields dynamically -->
                      </div>

                      <!-- Custom Fields section -->
                      <div style="border-top: 1px solid var(--border); padding-top: 0.75rem; margin-top: 0.5rem;">
                        <div class="flex justify-between align-center" style="margin-bottom: 0.5rem;">
                          <strong style="font-size: 0.8rem; color: var(--text);">Custom Placeholders:</strong>
                          <button id="add-custom-placeholder-btn" class="btn btn-secondary btn-sm" style="font-size: 0.75rem; padding: 0.2rem 0.5rem;">
                            <i class="fas fa-plus"></i> Add Custom Field
                          </button>
                        </div>
                        <div id="custom-placeholders-container" class="flex-column gap-2">
                          <!-- Custom input rows go here -->
                        </div>
                      </div>

                      <!-- File Details Ref & Date -->
                      <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 0.75rem; border-top: 1px solid var(--border); padding-top: 0.75rem; margin-top: 0.5rem;">
                        <div class="form-group">
                          <label class="form-label" style="font-size: 0.8rem; font-weight: 600;">Reference No.</label>
                          <input type="text" id="gen-active-ref-no" class="form-control" placeholder="Ref No." style="font-size: 0.85rem; padding: 0.4rem 0.5rem;">
                        </div>
                        <div class="form-group">
                          <label class="form-label" style="font-size: 0.8rem; font-weight: 600;">Issue Date</label>
                          <input type="date" id="gen-active-date" class="form-control" style="font-size: 0.85rem; padding: 0.4rem 0.5rem;">
                        </div>
                      </div>

                      ${Auth.hasPermission('templates.download') ? `
                        <button id="trigger-gen-and-export" class="btn btn-primary" style="margin-top: 0.5rem; width: 100%;"><i class="fas fa-download"></i> Generate & Download</button>
                      ` : `<p class="text-muted" style="font-size: 0.8rem; margin-top: 0.5rem;"><i class="fas fa-lock"></i> Template download/export permission is disabled for your account.</p>`}
                    </div>

                    <!-- Right: Live Preview -->
                    <div class="flex-column gap-3" style="background-color: var(--surface); padding: 1.5rem; border-radius: var(--radius-md); border: 1px solid var(--border); min-height: 450px;">
                      <h4 class="font-bold" style="font-size: 0.95rem; border-bottom: 1px solid var(--border); padding-bottom: 0.5rem; color: var(--primary);">2. Live Document Preview</h4>
                      
                      <!-- Preview Frame -->
                      <div id="active-document-live-preview" style="flex: 1; border: 1px solid var(--border); border-radius: var(--radius-sm); background-color: #fff; padding: 1.5rem; overflow-y: auto; max-height: 550px; min-height: 380px; position: relative;">
                        <!-- Renders live layout -->
                      </div>
                    </div>
                  </div>
                </div>

                <!-- Batch Mode Pane -->
                <div id="pane-batch-generation" style="display: none;">
                  <div class="flex-column gap-3" style="background-color: var(--background); padding: 1.5rem; border-radius: var(--radius-md); border: 1px solid var(--border);">
                    <h4 class="font-bold" style="font-size: 0.95rem; border-bottom: 1px solid var(--border); padding-bottom: 0.5rem; color: var(--primary);">Batch Document Compiler</h4>
                    
                    <!-- Settings -->
                    <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 1rem; align-items: flex-end; margin-bottom: 1.25rem;">
                      <div class="form-group">
                        <label class="form-label" style="font-size: 0.8rem; font-weight: 600;">Choose Master Template</label>
                        <select id="batch-template-select" class="form-control" style="font-size: 0.85rem; padding: 0.4rem 0.5rem;">
                          <option value="system">-- Use System Layout (HTML) --</option>
                          ${typeTemplates.map(t => `<option value="${t.templateId}">${t.name} (v${t.currentVersion})</option>`).join('')}
                        </select>
                      </div>
                      <div class="form-group">
                        <label class="form-label" style="font-size: 0.8rem; font-weight: 600;">Batch Reference Prefix</label>
                        <input type="text" id="batch-ref-prefix" class="form-control" placeholder="e.g. YSAICDS/CERT/" style="font-size: 0.85rem; padding: 0.4rem 0.5rem;">
                      </div>
                      ${Auth.hasPermission('templates.download') ? `
                        <div class="form-group">
                          <button id="trigger-batch-compile" class="btn btn-primary" style="width: 100%; padding: 0.45rem;"><i class="fas fa-file-archive"></i> Generate & Download ZIP</button>
                        </div>
                      ` : ''}
                    </div>

                    <!-- Search Filter Row -->
                    <div class="flex align-center gap-2 flex-wrap" style="background-color: var(--surface); padding: 0.75rem; border-radius: var(--radius-sm); border: 1px solid var(--border); margin-bottom: 1rem;">
                      <input type="text" id="batch-filter-search" class="form-control form-control-sm" placeholder="Search by name, registration..." style="max-width: 250px; font-size: 0.8rem;">
                      <select id="batch-filter-program" class="form-control form-control-sm" style="max-width: 180px; font-size: 0.8rem;">
                        <option value="">All Programs</option>
                        <option value="PhD CSE">PhD CSE</option>
                        <option value="B.Tech CSE">B.Tech CSE</option>
                        <option value="M.Tech AI">M.Tech AI</option>
                      </select>
                      <input type="text" id="batch-filter-batch" class="form-control form-control-sm" placeholder="Filter by Batch (e.g. 2024)" style="max-width: 180px; font-size: 0.8rem;">
                      <span id="batch-selected-count" style="margin-left: auto; font-size: 0.8rem; font-weight: 600; color: var(--primary);">0 students selected</span>
                    </div>

                    <!-- Students Checklist table -->
                    <div class="table-container" style="max-height: 350px; overflow-y: auto;">
                      <table class="data-table">
                        <thead>
                          <tr>
                            <th style="width: 40px;"><input type="checkbox" id="batch-select-all-students"></th>
                            <th>Student Name</th>
                            <th>Registration Number</th>
                            <th>Program / Semester</th>
                            <th>Batch</th>
                          </tr>
                        </thead>
                        <tbody id="batch-students-checklist-tbody">
                          ${allStudents.length === 0 ? `
                            <tr><td colspan="5" class="text-center text-muted">No students registered in database.</td></tr>
                          ` : allStudents.map(s => `
                            <tr class="batch-student-row" data-name="${s.name.toLowerCase()}" data-reg="${s.regNo.toLowerCase()}" data-prog="${(s.programme || '').toLowerCase()}" data-batch="${(s.batch || '').toLowerCase()}">
                              <td><input type="checkbox" class="batch-student-checkbox" value="${s.regNo}"></td>
                              <td class="font-semibold">${s.name}</td>
                              <td style="font-family: monospace;">${s.regNo}</td>
                              <td>${s.programme || 'N/A'} (Sem ${s.semester || '1'})</td>
                              <td>${s.batch || 'N/A'}</td>
                            </tr>
                          `).join('')}
                        </tbody>
                      </table>
                    </div>
                  </div>
                </div>
              </div>

              <!-- Tab 2: Manage Templates -->
              <div class="tab-pane" id="tab-templates-manage" style="display: none;">
                <div class="dashboard-grid" style="grid-template-columns: repeat(auto-fit, minmax(320px, 1fr)); gap: 1.5rem; display: grid;">
                  <!-- Left: List templates -->
                  <div class="flex-column gap-3" style="background-color: var(--background); padding: 1.5rem; border-radius: var(--radius-md); border: 1px solid var(--border);">
                    <h4 class="font-bold" style="font-size: 0.95rem; border-bottom: 1px solid var(--border); padding-bottom: 0.5rem; color: var(--primary);">Uploaded Master Templates</h4>
                    
                    <div class="flex-column gap-3" id="type-templates-list-container">
                      ${typeTemplates.length === 0 ? `
                        <div class="text-center text-muted" style="padding: 2rem;">No master templates uploaded for this document type.</div>
                      ` : typeTemplates.map(t => {
                        const latest = t.versions[t.versions.length - 1];
                        return `
                          <div class="template-item-card" style="background-color: var(--surface); border: 1px solid var(--border); border-radius: var(--radius-sm); padding: 1rem; position: relative;">
                            <div class="flex justify-between align-start">
                              <div>
                                <h5 class="font-bold" style="font-size: 0.9rem; color: var(--text);">${t.name}</h5>
                                <div style="font-size: 0.75rem; margin-top: 0.25rem;" class="text-muted">
                                  File: <strong style="color: var(--primary);">${latest.fileName}</strong><br>
                                  Active Version: <strong>v${t.currentVersion}</strong> (Updated: ${latest.uploadDate})
                                </div>
                              </div>
                              <div class="flex-column align-end gap-1">
                                ${t.isDefault ? `
                                  <span class="badge badge-success" style="font-size: 0.7rem;">Default Template</span>
                                ` : (Auth.hasPermission('templates.edit') ? `
                                  <button class="btn btn-secondary btn-sm set-template-default-btn" data-tid="${t.templateId}" style="font-size: 0.7rem; padding: 0.2rem 0.4rem;">Make Default</button>
                                ` : '')}
                              </div>
                            </div>

                            <!-- Actions Row -->
                            <div class="flex gap-2" style="margin-top: 0.8rem; border-top: 1px solid var(--border); padding-top: 0.5rem; font-size: 0.8rem;">
                              ${Auth.hasPermission('templates.download') ? `<button class="btn btn-secondary btn-sm download-templ-file-btn" data-tid="${t.templateId}" style="padding: 0.2rem 0.4rem; font-size: 0.75rem;"><i class="fas fa-download"></i> Download</button>` : ''}
                              <button class="btn btn-secondary btn-sm view-templ-versions-btn" data-tid="${t.templateId}" style="padding: 0.2rem 0.4rem; font-size: 0.75rem;"><i class="fas fa-history"></i> Versions</button>
                              ${Auth.hasPermission('templates.delete') ? `<button class="btn btn-danger btn-sm delete-templ-btn" data-tid="${t.templateId}" style="padding: 0.2rem 0.4rem; font-size: 0.75rem; margin-left: auto;"><i class="fas fa-trash-alt"></i></button>` : ''}
                            </div>
                          </div>
                        `;
                      }).join('')}
                    </div>
                  </div>

                  <!-- Right: Upload Form -->
                  ${Auth.hasPermission('templates.upload') ? `
                    <div class="flex-column gap-3" style="background-color: var(--background); padding: 1.5rem; border-radius: var(--radius-md); border: 1px solid var(--border); height: fit-content;">
                      <h4 class="font-bold" style="font-size: 0.95rem; border-bottom: 1px solid var(--border); padding-bottom: 0.5rem; color: var(--primary);">Upload New Template Design</h4>
                      
                      <form id="detail-upload-template-form" class="flex-column gap-3">
                        <div class="form-group">
                          <label class="form-label" style="font-size: 0.8rem; font-weight: 600;">Template Friendly Name</label>
                          <input type="text" id="detail-templ-name" class="form-control" placeholder="e.g. Bonafide CSE Master 2026" required style="font-size: 0.85rem; padding: 0.4rem 0.5rem;">
                        </div>
                        
                        <div class="form-group">
                          <label class="form-label" style="font-size: 0.8rem; font-weight: 600;">Select Template Design (DOCX, PDF, JPG/PNG)</label>
                          <input type="file" id="detail-templ-file" class="form-control" accept=".docx,.pdf,.jpg,.jpeg,.png" required style="font-size: 0.85rem;">
                        </div>

                        <div class="form-group">
                          <label class="form-label" style="font-size: 0.8rem; font-weight: 600;">Initial Version Code</label>
                          <input type="text" id="detail-templ-version" class="form-control" placeholder="e.g. 1.0" value="1.0" required style="font-size: 0.85rem; padding: 0.4rem 0.5rem;">
                        </div>

                        <div class="form-group">
                          <label class="form-label" style="font-size: 0.8rem; font-weight: 600;">Description / Changelog</label>
                          <textarea id="detail-templ-desc" class="form-control" rows="2" placeholder="Describe this template format..." style="font-size: 0.85rem; padding: 0.4rem 0.5rem; resize: none;"></textarea>
                        </div>

                        <button type="submit" class="btn btn-primary" style="width: 100%;"><i class="fas fa-upload"></i> Upload & Register Template</button>
                      </form>
                    </div>
                  ` : `
                    <div class="flex-column gap-2" style="background-color: var(--background); padding: 1.5rem; border-radius: var(--radius-md); border: 1px solid var(--border); height: fit-content;">
                      <h4 class="font-bold" style="font-size: 0.95rem; color: var(--text-muted);"><i class="fas fa-lock"></i> Upload Disabled</h4>
                      <p class="text-muted" style="font-size: 0.85rem;">You do not have permission to upload master templates.</p>
                    </div>
                  `}
                </div>
              </div>

              <!-- Tab 3: History -->
              <div class="tab-pane" id="tab-history" style="display: none;">
                <div class="flex-column gap-3" style="background-color: var(--background); padding: 1.5rem; border-radius: var(--radius-md); border: 1px solid var(--border);">
                  <h4 class="font-bold" style="font-size: 0.95rem; border-bottom: 1px solid var(--border); padding-bottom: 0.5rem; color: var(--primary);">Completed Generated Documents Log</h4>
                  
                  <div class="table-container">
                    <table class="data-table">
                      <thead>
                        <tr>
                          <th>Ref Number</th>
                          <th>Student Recipient</th>
                          <th>Generated By</th>
                          <th>Date & Time</th>
                          <th>Source Template</th>
                          <th>Actions</th>
                        </tr>
                      </thead>
                      <tbody id="detail-history-tbody">
                        ${historyDocs.length === 0 ? `
                          <tr><td colspan="6" class="text-center text-muted">No documents generated yet under this type.</td></tr>
                        ` : historyDocs.map(g => `
                          <tr>
                            <td style="font-family: monospace;" class="font-semibold">${g.docId}</td>
                            <td>
                              <div class="font-semibold">${g.studentName || g.generatedFor}</div>
                              <div style="font-size: 0.8rem;" class="text-muted">Reg No: ${g.studentRegNo || '-'}</div>
                            </td>
                            <td>${g.generatedBy || g.uploadedBy || 'System'}</td>
                            <td>${new Date(g.dateGenerated || g.uploadDate).toLocaleString()}</td>
                            <td>
                              <span class="badge badge-info" style="font-size: 0.75rem;">
                                ${g.purpose && g.purpose.includes('Generated using custom') ? 'Custom File Template' : 'System Predefined Layout'}
                              </span>
                            </td>
                            <td>
                              <div class="flex gap-1">
                                ${Auth.hasPermission('templates.download') ? `
                                  <button class="btn btn-primary btn-sm download-history-file-btn" data-id="${g.docId}">
                                    <i class="fas fa-download"></i> Download
                                  </button>
                                ` : ''}
                                ${Auth.hasPermission('templates.delete') ? `
                                  <button class="btn btn-danger btn-sm delete-history-doc-btn" data-id="${g.docId}">
                                    <i class="fas fa-trash-alt"></i>
                                  </button>
                                ` : ''}
                              </div>
                            </td>
                          </tr>
                        `).join('')}
                      </tbody>
                    </table>
                  </div>
                </div>
              </div>
            </div>
          </div>
        `;
      }

      case 'phd_generate_doc': {
        return '';
        /*
          <div class="panel animate-fade-in">
            <div class="flex align-center justify-between flex-wrap gap-2" style="margin-bottom: 1.5rem; border-bottom: 1px solid var(--border); padding-bottom: 1rem;">
              <div>
                <h3 class="panel-title"><i class="fas fa-wand-magic-sparkles" style="color: var(--primary);"></i> Student Document Generator</h3>
                <p class="text-muted" style="font-size: 0.85rem; margin-top: 0.25rem;">Generate official documents by selecting a student (UG/PG/PhD) and custom-editing the pre-filled letterhead contents before printing.</p>
              </div>
              <button id="back-to-templates-repo" class="btn btn-secondary btn-sm">
                <i class="fas fa-arrow-left"></i> Back to Templates
              </button>
            </div>

            <div class="dashboard-grid" style="grid-template-columns: repeat(auto-fit, minmax(320px, 1fr)); gap: 1.5rem; display: grid;">
              <!-- Left Sidebar: Selection & Options -->
              <div class="flex-column gap-3" style="background-color: var(--background); padding: 1.5rem; border-radius: var(--radius-md); border: 1px solid var(--border); height: fit-content; max-width: 100%;">
                <h4 class="font-bold" style="font-size: 1rem; border-bottom: 1px solid var(--border); padding-bottom: 0.5rem; color: var(--primary);">Generator Settings</h4>
                
                <div class="form-group">
                  <label class="form-label">Select Predefined Format</label>
                  <select id="gen-doc-category" class="form-control" style="padding-left: 1rem;" required>
                    <option value="">-- Choose Category --</option>
                    <option value="bonafide">Bonafide Certificate</option>
                    <option value="character">Character Certificate</option>
                    <option value="equivalence">Equivalence Certificate</option>
                    <option value="guide_allotment">Guide Allotment Letter</option>
                    <option value="lor">Letter of Recommendation (LOR)</option>
                    <option value="noc">No Objection Certificate (NOC)</option>
                    <option value="synopsis_notice">PhD Synopsis Notice</option>
                    <option value="synopsis_viva">PhD Synopsis Viva Notice</option>
                    <option value="thesis_notice">PhD Thesis Notice</option>
                    <option value="thesis_viva">PhD Thesis Viva Notice</option>
                    <option value="dept_notice">Departmental Notice</option>
                    <option value="synopsis_forwarding">Synopsis Forwarding Letter</option>
                    <option value="thesis_forwarding">Thesis Forwarding Letter</option>
                  </select>
                </div>

                <div class="form-group" id="gen-template-select-group" style="display: none;">
                  <label class="form-label">Select Custom Template File</label>
                  <select id="gen-template-select" class="form-control" style="padding-left: 1rem;">
                    <option value="system">-- Use System Layout (HTML) --</option>
                  </select>
                </div>

                <div class="form-group">
                  <label class="form-label">Select Student (UG, PG, PhD)</label>
                  <select id="gen-scholar-select" class="form-control" style="padding-left: 1rem;" required>
                    <option value="">-- Select Student --</option>
                    ${students.map(s => `<option value="${s.regNo}">${s.name} (${s.regNo} - ${s.type || 'Student'})</option>`).join('')}
                  </select>
                </div>

                <div class="form-group">
                  <label class="form-label">Document Ref/Serial No.</label>
                  <input type="text" id="gen-doc-ref" class="form-control" placeholder="e.g. YSAICDS/Doc/2026/045" style="padding-left: 1rem;" required>
                </div>

                <div class="form-group">
                  <label class="form-label">Date of Issue</label>
                  <input type="date" id="gen-doc-date" class="form-control" style="padding-left: 1rem;" required>
                </div>

                <!-- Custom Template Download Section (visible if a custom template exists) -->
                <div id="custom-template-notice" style="display: none; padding: 0.75rem; border-radius: var(--radius-sm); border: 1px solid #bbf7d0; background-color: #f0fdf4; font-size: 0.8rem; color: #15803d; margin-top: 0.5rem;">
                  <i class="fas fa-file-arrow-down" style="margin-right: 0.25rem;"></i> <strong>Custom Template File Available:</strong><br>
                  <a href="#" id="download-custom-template-file" style="color: var(--primary); text-decoration: underline; font-weight: bold; display: inline-block; margin-top: 0.25rem;">Download Custom Template (.docx/.pdf)</a>
                </div>

                <button id="generate-preview-btn" class="btn btn-primary" style="width: 100%; margin-top: 1rem; justify-content: center;">
                  <i class="fas fa-rotate"></i> Update Live Preview
                </button>
              </div>

              <!-- Right Pane: Live Visual Preview and Printing -->
              <div class="flex-column gap-3" style="min-width: 0;">
                <div class="flex justify-between align-center flex-wrap gap-2">
                  <h4 class="font-bold" style="font-size: 1rem; color: var(--text);">Live Interactive Preview (Click text to edit)</h4>
                  <button id="print-generated-doc-btn" class="btn btn-primary btn-sm" disabled>
                    <i class="fas fa-print"></i> Print / Save as PDF
                  </button>
                </div>

                <div id="live-preview-editor-container" class="border rounded" style="background-color: var(--background); padding: 1rem; min-height: 500px; box-shadow: var(--shadow-sm); overflow-y: auto; max-height: 700px; display: flex; flex-direction: column;">
                  <div class="text-center text-muted" style="margin-top: 150px; width: 100%;">
                    <i class="fas fa-wand-magic-sparkles" style="font-size: 3rem; color: var(--text-muted); opacity: 0.5; margin-bottom: 1rem;"></i>
                    <p>Select a document category and a scholar to populate the live preview.</p>
                  </div>
                </div>
              </div>
            </div>
          </div>
        */
      }

      case 'student_portal': {
        return await renderStudentPortalView(session);
      }

      case 'global_search': {
        if (session.role === 'student') {
          return await renderStudentPortalView(session);
        }
        const query = (appController.searchQuery || '').toLowerCase().trim();
        const canViewStudents = Auth.hasPermission('students.view');
        const canViewPhd = Auth.hasPermission('phd.view');
        const canViewAnyStudent = canViewStudents || canViewPhd;
        const canViewFaculty = Auth.hasPermission('faculty.view');
        const canViewStaff = Auth.hasPermission('staff.view');
        const canViewVault = Auth.hasPermission('vault.view');

        const [students, faculty, staff, documents] = await Promise.all([
          canViewAnyStudent ? VaultDB.getAll('students') : Promise.resolve([]),
          canViewFaculty ? VaultDB.getAll('faculty') : Promise.resolve([]),
          canViewStaff ? VaultDB.getAll('staff') : Promise.resolve([]),
          canViewVault ? VaultDB.getAll('documents') : Promise.resolve([])
        ]);

        // Filter arrays respecting module permissions
        const matchStudents = students.filter(s => {
          const isPhdStu = s.type === 'PhD';
          if (isPhdStu && !canViewPhd) return false;
          if (!isPhdStu && !canViewStudents) return false;
          return (
            s.name.toLowerCase().includes(query) ||
            s.regNo.toLowerCase().includes(query) ||
            (s.rollNo && s.rollNo.toLowerCase().includes(query)) ||
            (s.batch && s.batch.toLowerCase().includes(query)) ||
            (s.programme && s.programme.toLowerCase().includes(query)) ||
            (Auth.hasPermission('phd.supervisor.view') && s.supervisor && s.supervisor.toLowerCase().includes(query))
          );
        });

        const matchFaculty = canViewFaculty ? faculty.filter(f =>
          f.name.toLowerCase().includes(query) ||
          f.facultyId.toLowerCase().includes(query) ||
          (f.specialization && f.specialization.toLowerCase().includes(query))
        ) : [];

        const matchStaff = canViewStaff ? staff.filter(s =>
          s.name.toLowerCase().includes(query) ||
          s.staffId.toLowerCase().includes(query) ||
          (s.designation && s.designation.toLowerCase().includes(query))
        ) : [];

        const matchDocs = canViewVault ? documents.filter(d =>
          (d.name.toLowerCase().includes(query) ||
          (d.description && d.description.toLowerCase().includes(query)) ||
          (d.category && d.category.toLowerCase().includes(query))) &&
          (!d.restricted || Auth.hasPermission('vault.restricted.access'))
        ) : [];

        const totalResults = matchStudents.length + matchFaculty.length + matchStaff.length + matchDocs.length;

        return `
          <div class="panel animate-fade-in">
            <h2>Global Search Results</h2>
            <p class="text-muted" style="margin-top: 0.25rem;">Found <strong>${totalResults}</strong> matching results for query: <strong style="color: var(--primary);">"${query}"</strong></p>
          </div>

          <div class="flex-column gap-3">
            ${canViewAnyStudent ? `
            <!-- Student Matches -->
            <div class="panel">
              <h3 class="panel-title" style="color: var(--primary); margin-bottom: 1rem;"><i class="fas fa-graduation-cap"></i> Student Matches (${matchStudents.length})</h3>
              <div class="table-container">
                <table class="data-table">
                  <thead>
                    <tr>
                      <th>Reg No.</th>
                      <th>Type</th>
                      <th>Name</th>
                      <th>Programme</th>
                      <th>Batch</th>
                      <th>Action</th>
                    </tr>
                  </thead>
                  <tbody>
                    ${matchStudents.length === 0 ? `
                      <tr><td colspan="6" class="text-center text-muted">No student matches.</td></tr>
                    ` : matchStudents.map(s => `
                      <tr>
                        <td style="font-family: monospace;" class="font-semibold">${s.regNo}</td>
                        <td><span class="badge badge-info">${s.type}</span></td>
                        <td class="font-semibold">${s.name}</td>
                        <td>${s.programme}</td>
                        <td>${s.batch}</td>
                        <td>
                          ${(s.type === 'PhD' ? Auth.hasPermission('phd.profile') : Auth.hasPermission('students.profile')) ? `
                            <button class="btn btn-secondary btn-sm quick-search-navigate" data-view="${s.type === 'PhD' ? 'phd_profile_detail' : s.type === 'UG' ? 'ug_students' : 'pg_students'}" data-id="${s.regNo}">
                              Go To Profile
                            </button>
                          ` : '<span class="text-muted" style="font-size:0.8rem;">View Only</span>'}
                        </td>
                      </tr>
                    `).join('')}
                  </tbody>
                </table>
              </div>
            </div>
            ` : ''}

            ${canViewFaculty ? `
            <!-- Faculty Matches -->
            <div class="panel">
              <h3 class="panel-title" style="color: var(--success); margin-bottom: 1rem;"><i class="fas fa-user-tie"></i> Faculty Matches (${matchFaculty.length})</h3>
              <div class="table-container">
                <table class="data-table">
                  <thead>
                    <tr>
                      <th>ID</th>
                      <th>Name</th>
                      <th>Designation</th>
                      <th>Specialization</th>
                      <th>Action</th>
                    </tr>
                  </thead>
                  <tbody>
                    ${matchFaculty.length === 0 ? `
                      <tr><td colspan="5" class="text-center text-muted">No faculty matches.</td></tr>
                    ` : matchFaculty.map(f => `
                      <tr>
                        <td style="font-family: monospace;" class="font-semibold">${f.facultyId}</td>
                        <td class="font-semibold">${f.name}</td>
                        <td>${f.designation}</td>
                        <td>${f.specialization || '-'}</td>
                        <td>
                          <button class="btn btn-secondary btn-sm quick-search-navigate" data-view="faculty" data-id="${f.facultyId}">
                            Go To Directory
                          </button>
                        </td>
                      </tr>
                    `).join('')}
                  </tbody>
                </table>
              </div>
            </div>
            ` : ''}

            ${canViewVault ? `
            <!-- Documents Matches -->
            <div class="panel">
              <h3 class="panel-title" style="color: var(--danger); margin-bottom: 1rem;"><i class="fas fa-file-invoice"></i> Repository Matches (${matchDocs.length})</h3>
              <div class="table-container">
                <table class="data-table">
                  <thead>
                    <tr>
                      <th>Document Name</th>
                      <th>Category</th>
                      <th>Uploaded By</th>
                      <th>Date</th>
                      <th>Action</th>
                    </tr>
                  </thead>
                  <tbody>
                    ${matchDocs.length === 0 ? `
                      <tr><td colspan="5" class="text-center text-muted">No document matches.</td></tr>
                    ` : matchDocs.map(d => `
                      <tr>
                        <td class="font-semibold">${d.name}</td>
                        <td><span class="badge badge-secondary">${d.category}</span></td>
                        <td>${d.uploadedBy}</td>
                        <td>${new Date(d.uploadDate).toLocaleDateString()}</td>
                        <td>
                            <div class="flex gap-1 align-center">
                              <button class="btn btn-secondary btn-sm" onclick="window.viewDocument('${d.fileBase64.replace(/'/g, "\\'")}', '${d.name.replace(/'/g, "\\'")}')" title="Show"><i class="fas fa-eye"></i></button>
                              ${Auth.hasPermission('vault.print') ? `<button class="btn btn-secondary btn-sm" onclick="window.printDocument('${d.fileBase64.replace(/'/g, "\\'")}', '${d.name.replace(/'/g, "\\'")}')" title="Print"><i class="fas fa-print"></i></button>` : ''}
                              ${Auth.hasPermission('vault.download') ? `<button class="btn btn-secondary btn-sm" onclick="window.downloadDocument('${d.fileBase64.replace(/'/g, "\\'")}', '${d.name.replace(/'/g, "\\'")}')" title="Download"><i class="fas fa-download"></i></button>` : ''}
                            </div>
                        </td>
                      </tr>
                    `).join('')}
                  </tbody>
                </table>
              </div>
            </div>
            ` : ''}
          </div>
        `;
      }

      case 'admin_backups': {
        const canModifySettings = Auth.hasPermission('admin.settings.modify');
        const logs = Auth.hasPermission('admin.logs.view') ? await VaultDB.getAll('activity_logs') : [];
        const backupLogs = logs.filter(l => l.action.includes('BACKUP') || l.action.includes('RESTORE'));

        return `
          <div class="panel animate-fade-in">
            <h3 class="panel-title" style="margin-bottom: 1.5rem;"><i class="fas fa-download" style="color: var(--primary);"></i> Database Backup & Restore</h3>
            
            <div class="flex flex-wrap gap-2">
              <div class="panel flex-column gap-2" style="flex: 1; min-width: 280px; margin-bottom: 0; background-color: var(--background);">
                <h4 class="font-bold"><i class="fas fa-file-export" style="color: var(--primary);"></i> Database Export</h4>
                <p style="font-size: 0.85rem; color: var(--text-muted);">Download a copy of all information, student directories, logs, settings, and documents as a local JSON file.</p>
                ${Auth.hasPermission('admin.settings.view') || canModifySettings ? `
                  <button id="trigger-export-btn" class="btn btn-primary w-100" style="margin-top: auto; font-weight: 700;">
                    <i class="fas fa-file-download"></i> Download JSON Backup
                  </button>
                ` : ''}
              </div>

              ${canModifySettings ? `
                <div class="panel flex-column gap-2" style="flex: 1; min-width: 280px; margin-bottom: 0; background-color: var(--background);">
                  <h4 class="font-bold"><i class="fas fa-file-import" style="color: var(--secondary);"></i> Database Restore</h4>
                  <p style="font-size: 0.85rem; color: var(--text-muted);">Warning: Restoring the database will replace all current database entries and documents with the backup file data.</p>
                  <div class="form-group" style="margin-top: 0.5rem;">
                    <input type="file" id="restore-file-input" class="form-control" accept="application/json">
                  </div>
                  <button id="trigger-restore-btn" class="btn btn-secondary w-100" style="border-color: var(--secondary); color: var(--secondary); margin-top: auto;">
                    <i class="fas fa-upload"></i> Restore from JSON
                  </button>
                </div>

                <div class="panel flex-column gap-2" style="flex: 1; min-width: 280px; margin-bottom: 0; background-color: var(--background);">
                  <h4 class="font-bold"><i class="fas fa-undo-alt" style="color: var(--danger);"></i> Restore Seed Data</h4>
                  <p style="font-size: 0.85rem; color: var(--text-muted);">Reset the entire database back to default seeded records. Restores all original PhD scholars, faculty, and staff lists.</p>
                  <button id="trigger-seed-reset-btn" class="btn btn-danger w-100" style="margin-top: auto; font-weight: 700;">
                    <i class="fas fa-undo-alt"></i> Restore Default Seed Lists
                  </button>
                </div>
              ` : `
                <div class="panel flex-column gap-2" style="flex: 1; min-width: 280px; margin-bottom: 0; background-color: var(--background);">
                  <h4 class="font-bold text-muted"><i class="fas fa-lock"></i> Modification Disabled</h4>
                  <p style="font-size: 0.85rem; color: var(--text-muted);">Database restore, seed reset, and AI key modification require the <strong>Modify System Settings</strong> permission.</p>
                </div>
              `}
            </div>
          </div>

          ${canModifySettings ? `
            <div class="panel animate-fade-in" style="margin-top: 1.5rem;">
              <h3 class="panel-title" style="margin-bottom: 1rem;"><i class="fas fa-brain" style="color: var(--primary);"></i> Gemini AI Document Auto-Extraction</h3>
              <p style="font-size: 0.85rem; color: var(--text-muted); margin-bottom: 1.5rem;">
                Provide a Gemini API Key to enable high-precision AI document scanning. When you upload any student document (e.g. Allocation Letters, Synopsis Letters, Progress Reports, NOCs), Gemini will automatically parse the content to update the student's profile details automatically.
              </p>
              <div class="flex gap-2 align-end flex-wrap">
                <div class="form-group" style="margin-bottom: 0; flex: 1; min-width: 250px;">
                  <label class="form-label">Gemini API Key</label>
                  <input type="password" id="gemini-api-key-input" class="form-control" placeholder="Enter your Gemini API Key..." style="padding-left:1rem;">
                </div>
                <button id="save-gemini-key-btn" class="btn btn-primary" style="height: 38px;">Save Key</button>
                <button id="clear-gemini-key-btn" class="btn btn-secondary" style="height: 38px;">Clear Key</button>
              </div>
              <div id="gemini-key-status" style="font-size: 0.85rem; margin-top: 0.75rem; font-weight: 600;"></div>
            </div>
          ` : ''}

          <div class="panel">
            <h3 class="panel-title" style="margin-bottom: 1rem;"><i class="fas fa-history"></i> Backup History Logs</h3>
            <div class="table-container">
              <table class="data-table">
                <thead>
                  <tr>
                    <th>Timestamp</th>
                    <th>Admin Name</th>
                    <th>Operation</th>
                    <th>Details</th>
                  </tr>
                </thead>
                <tbody>
                  ${backupLogs.length === 0 ? `
                    <tr><td colspan="4" class="text-center text-muted">No backup transactions logged yet.</td></tr>
                  ` : backupLogs.map(b => `
                    <tr>
                      <td class="log-time">${new Date(b.timestamp).toLocaleString()}</td>
                      <td>${b.userName}</td>
                      <td><span class="badge ${b.action.includes('RESTORE') ? 'badge-danger' : 'badge-success'}">${b.action}</span></td>
                      <td>${b.details}</td>
                    </tr>
                  `).join('')}
                </tbody>
              </table>
            </div>
          </div>
        `;
      }

      case 'admin_users': {
        return await renderUserManagementView(session);
      }

      case 'admin_logs': {
        const logs = await VaultDB.getAll('activity_logs');
        logs.sort((a, b) => new Date(b.timestamp) - new Date(a.timestamp));

        return `
          <div class="panel animate-fade-in">
            <div class="panel-header">
              <div>
                <h3 class="panel-title"><i class="fas fa-history"></i> Audit Trail & Logs</h3>
                <p class="text-muted" style="font-size: 0.85rem; margin-top: 0.25rem;">Security event tracker logs all logins, imports, exports, student edits, and database updates.</p>
              </div>
            </div>

            <div style="background-color: var(--background); padding: 1rem; border-radius: var(--radius-md); margin-bottom: 1.5rem;">
              <div style="position: relative; max-width: 320px;">
                <input type="text" id="log-search-input" class="form-control" placeholder="Filter by User, Action, or Details..." style="padding-left: 2rem; font-size: 0.9rem;">
                <i class="fas fa-search" style="position: absolute; left: 0.75rem; top: 50%; transform: translateY(-50%); color: var(--text-muted);"></i>
              </div>
            </div>

            <div class="table-container">
              <table class="data-table">
                <thead>
                  <tr>
                    <th>Timestamp</th>
                    <th>User / Admin</th>
                    <th>Action</th>
                    <th>Details</th>
                  </tr>
                </thead>
                <tbody id="log-table-tbody">
                  ${logs.length === 0 ? `
                    <tr><td colspan="4" class="text-center text-muted">No activity logs recorded.</td></tr>
                  ` : logs.map(l => `
                    <tr>
                      <td class="log-time" style="white-space: nowrap;">${new Date(l.timestamp).toLocaleString()}</td>
                      <td>
                        <div class="font-semibold">${l.userName}</div>
                        <div class="text-muted" style="font-size: 0.75rem;">${l.userRole || '-'}</div>
                      </td>
                      <td>
                        <span class="badge badge-secondary" style="font-family: monospace;">${l.action}</span>
                      </td>
                      <td style="white-space: normal; max-width: 400px; word-break: break-all;">${l.details}</td>
                    </tr>
                  `).join('')}
                </tbody>
              </table>
            </div>
          </div>
        `;
      }

      default:
        return `
          <div class="panel text-center p-5">
            <i class="fas fa-helmet-safety text-warning" style="font-size: 4rem; margin-bottom: 1.5rem;"></i>
            <h2>View not implemented</h2>
          </div>
        `;
    }
  }

  // Render a specific sub-tab HTML inside the PhD Scholar Detail Panel
  static renderPhdTab(p, tab) {
    const canEditPhd = Auth.hasPermission('phd.edit');
    const canUploadPhdDocs = Auth.hasPermission('phd.docs.upload');
    const canDownloadPhdDocs = Auth.hasPermission('phd.docs.download');
    const canDeletePhdDocs = Auth.hasPermission('phd.docs.delete');
    const canPrintPhdDocs = Auth.hasPermission('vault.print');
    const canViewPhdSupervisors = Auth.hasPermission('phd.supervisor.view');
    const canViewPhdVault = Auth.hasPermission('phd.vault.view');
    const canViewPhdMarks = Auth.hasPermission('phd.marks.view');
    const canViewPhdProgress = Auth.hasPermission('phd.progress.view');
    
    // Helper to get vault document record across all slots and fallbacks
    const hasDocPayload = (d) => !!(d && (d.fileBase64 || d.file || (typeof d === 'string' && d.trim().length > 0)));

    const getLegacyArrayDoc = (key) => {
      if (!Array.isArray(p.documents) || p.documents.length === 0) return null;
      const legacyAliasMap = {
        racCommitteeOrder: ['research supervisor & committee allocation letter', 'rgc letter', 'guide allocation letter', 'raccommitteeorder'],
        guideLetter: ['research supervisor & committee allocation letter', 'guide allocation letter', 'rgc letter', 'guideletter'],
        revisedCommitteeOrder: ['revised supervisor & committee allocation letter', 'revisedcommitteeorder'],
        synopsisNotice: ['synopsis viva notice', 'synopsisnotice'],
        synopsisSubmission: ['synopsis forwarding letter', 'synopsis documents', 'synopsissubmission'],
        synopsisApproval: ['synopsis approval letter', 'synopsis approval', 'synopsisapproval'],
        progressReportNotice: ['progress report notice (every semester)', 'progress reports', 'progressreportnotice'],
        preThesisNotice: ['pre-thesis viva notice', 'prethesisnotice'],
        preThesisSubmission: ['pre-thesis submission forwarding letter', 'prethesissubmission'],
        preThesisApproval: ['pre-thesis approval letter', 'prethesisapproval'],
        finalThesisNotice: ['final viva notice', 'viva documents', 'finalthesisnotice'],
        finalThesisSubmission: ['thesis submission forwarding letter', 'thesis submission receipt', 'thesis', 'finalthesissubmission'],
        finalThesisApproval: ['thesis approval letter', 'degree notification', 'finalthesisapproval'],
        noDues: ['no dues slip', 'no dues', 'nodues'],
        customDocument: ['other', 'other official document', 'customdocument']
      };
      const aliases = legacyAliasMap[key] || [key.toLowerCase()];
      for (let i = p.documents.length - 1; i >= 0; i--) {
        const d = p.documents[i];
        const t = String(d.slotKey || d.slot || d.docType || '').toLowerCase().trim();
        if (aliases.includes(t) && hasDocPayload(d)) {
          return d;
        }
      }
      return null;
    };

    const getVaultDoc = (key) => {
      if (p.vault && hasDocPayload(p.vault[key])) return p.vault[key];
      if (key === 'racCommitteeOrder') {
        if (p.vault && hasDocPayload(p.vault.racCommitteeOrder)) return p.vault.racCommitteeOrder;
        if (p.vault && hasDocPayload(p.vault.guideLetter)) return p.vault.guideLetter;
        if (p.racCommitteeOrder) return { name: `RGC_Order_${p.regNo}.pdf`, fileBase64: p.racCommitteeOrder, uploadDate: new Date().toISOString() };
        if (p.guideAllocationLetter) return { name: `Guide_Allocation_${p.regNo}.pdf`, fileBase64: p.guideAllocationLetter, uploadDate: new Date().toISOString() };
      }
      if (key === 'guideLetter') {
        if (p.vault && hasDocPayload(p.vault.guideLetter)) return p.vault.guideLetter;
        if (p.vault && hasDocPayload(p.vault.racCommitteeOrder)) return p.vault.racCommitteeOrder;
        if (p.guideAllocationLetter) return { name: `Guide_Allocation_${p.regNo}.pdf`, fileBase64: p.guideAllocationLetter, uploadDate: new Date().toISOString() };
        if (p.racCommitteeOrder) return { name: `RGC_Order_${p.regNo}.pdf`, fileBase64: p.racCommitteeOrder, uploadDate: new Date().toISOString() };
      }
      if (key === 'revisedCommitteeOrder') {
        if (p.vault && hasDocPayload(p.vault.revisedCommitteeOrder)) return p.vault.revisedCommitteeOrder;
      }
      if (key === 'synopsisNotice') {
        if (p.vault && hasDocPayload(p.vault.synopsisNotice)) return p.vault.synopsisNotice;
        if (p.synopsisNotice) return { name: `Synopsis_Notice_${p.regNo}.pdf`, fileBase64: p.synopsisNotice, uploadDate: new Date().toISOString() };
      }
      if (key === 'synopsisSubmission') {
        if (p.vault && hasDocPayload(p.vault.synopsisSubmission)) return p.vault.synopsisSubmission;
        if (p.synopsisSubmission) return { name: `Synopsis_Forwarding_${p.regNo}.pdf`, fileBase64: p.synopsisSubmission, uploadDate: new Date().toISOString() };
      }
      if (key === 'synopsisApproval') {
        if (p.vault && hasDocPayload(p.vault.synopsisApproval)) return p.vault.synopsisApproval;
        if (p.synopsisApproval) return { name: `Synopsis_Approval_${p.regNo}.pdf`, fileBase64: p.synopsisApproval, uploadDate: new Date().toISOString() };
      }
      if (key === 'progressReportNotice') {
        if (p.vault && hasDocPayload(p.vault.progressReportNotice)) return p.vault.progressReportNotice;
        if (p.progressReportNotice) return { name: `Progress_Notice_${p.regNo}.pdf`, fileBase64: p.progressReportNotice, uploadDate: new Date().toISOString() };
      }
      if (key === 'preThesisNotice') {
        if (p.vault && hasDocPayload(p.vault.preThesisNotice)) return p.vault.preThesisNotice;
        if (p.preThesisNotice) return { name: `Pre_Thesis_Notice_${p.regNo}.pdf`, fileBase64: p.preThesisNotice, uploadDate: new Date().toISOString() };
      }
      if (key === 'preThesisSubmission') {
        if (p.vault && hasDocPayload(p.vault.preThesisSubmission)) return p.vault.preThesisSubmission;
        if (p.preThesisSubmission) return { name: `Pre_Thesis_Forwarding_${p.regNo}.pdf`, fileBase64: p.preThesisSubmission, uploadDate: new Date().toISOString() };
      }
      if (key === 'preThesisApproval') {
        if (p.vault && hasDocPayload(p.vault.preThesisApproval)) return p.vault.preThesisApproval;
        if (p.preThesisApproval) return { name: `Pre_Thesis_Approval_${p.regNo}.pdf`, fileBase64: p.preThesisApproval, uploadDate: new Date().toISOString() };
      }
      if (key === 'finalThesisNotice') {
        if (p.vault && hasDocPayload(p.vault.finalThesisNotice)) return p.vault.finalThesisNotice;
        if (p.finalThesisNotice) return { name: `Final_Viva_Notice_${p.regNo}.pdf`, fileBase64: p.finalThesisNotice, uploadDate: new Date().toISOString() };
      }
      if (key === 'finalThesisSubmission') {
        if (p.vault && hasDocPayload(p.vault.finalThesisSubmission)) return p.vault.finalThesisSubmission;
        if (p.thesisSubmission) return { name: `Thesis_Forwarding_${p.regNo}.pdf`, fileBase64: p.thesisSubmission, uploadDate: new Date().toISOString() };
      }
      if (key === 'finalThesisApproval') {
        if (p.vault && hasDocPayload(p.vault.finalThesisApproval)) return p.vault.finalThesisApproval;
        if (p.thesisApproval) return { name: `Thesis_Approval_${p.regNo}.pdf`, fileBase64: p.thesisApproval, uploadDate: new Date().toISOString() };
      }
      if (key === 'noDues') {
        if (p.vault && hasDocPayload(p.vault.noDues)) return p.vault.noDues;
        if (p.noDuesFile) return { name: `No_Dues_${p.regNo}.pdf`, fileBase64: p.noDuesFile, uploadDate: new Date().toISOString() };
        if (p.noDues && typeof p.noDues === 'string') return { name: `No_Dues_${p.regNo}.pdf`, fileBase64: p.noDues, uploadDate: new Date().toISOString() };
      }
      if (key === 'plagiarismReport') {
        if (p.vault && hasDocPayload(p.vault.plagiarismReport)) return p.vault.plagiarismReport;
        if (p.plagiarismFile) return { name: `Plagiarism_Report_${p.regNo}.pdf`, fileBase64: p.plagiarismFile, uploadDate: new Date().toISOString() };
      }
      if (key === 'feeReceipt') {
        if (p.vault && hasDocPayload(p.vault.feeReceipt)) return p.vault.feeReceipt;
        if (p.feeSlipFile) return { name: `Fee_Slip_${p.regNo}.pdf`, fileBase64: p.feeSlipFile, uploadDate: new Date().toISOString() };
      }
      if (key === 'customDocument') {
        if (p.vault && hasDocPayload(p.vault.customDocument)) return p.vault.customDocument;
        if (Array.isArray(p.vaultFiles) && p.vaultFiles.length > 0) {
          const valid = p.vaultFiles.filter(hasDocPayload);
          if (valid.length > 0) return valid[valid.length - 1];
        }
      }
      const legacyDoc = getLegacyArrayDoc(key);
      if (legacyDoc) return legacyDoc;
      return null;
    };

    // Helper to render standard document action pills across all cards & categories
    const renderDocActions = (doc, fallbackName, deleteKey) => {
      const hasContent = doc && (doc.fileBase64 || doc.file || typeof doc === 'string');

      if (!hasContent) {
        return `
          <div class="flex gap-2 align-center">
            <span class="text-muted" style="font-size: 0.82rem; font-style: italic;">No document uploaded</span>
            ${canUploadPhdDocs && deleteKey ? `
              <button type="button" class="btn btn-outline-primary btn-sm" onclick="window.openDirectSlotUploadModal('${p.regNo}', '${deleteKey}')" title="Upload Document for this Category" style="padding: 0.2rem 0.55rem; font-size: 0.78rem;">
                <i class="fas fa-arrow-up-from-bracket"></i> Upload
              </button>
            ` : ''}
          </div>
        `;
      }

      const fileData = doc.fileBase64 || doc.file || doc;
      const fileName = doc.name || fallbackName || `Document_${p.regNo}.pdf`;
      const docKey = window.cacheDoc(fileData, fileName);

      return `
        <div class="flex gap-1 align-center flex-wrap">
          <button type="button" class="btn btn-secondary btn-sm" onclick="window.viewDocByKey('${docKey}')" title="View Document" style="padding: 0.25rem 0.5rem; font-size: 0.8rem;">
            <i class="fas fa-eye text-primary"></i> View
          </button>
          ${canDownloadPhdDocs ? `
            <button type="button" class="btn btn-secondary btn-sm" onclick="window.downloadDocByKey('${docKey}')" title="Download Document" style="padding: 0.25rem 0.5rem; font-size: 0.8rem;">
              <i class="fas fa-download"></i> Download
            </button>
          ` : ''}
          ${canPrintPhdDocs ? `
            <button type="button" class="btn btn-secondary btn-sm" onclick="window.printDocByKey('${docKey}')" title="Print Document" style="padding: 0.25rem 0.5rem; font-size: 0.8rem;">
              <i class="fas fa-print"></i> Print
            </button>
          ` : ''}
          ${canUploadPhdDocs && deleteKey ? `
            <button type="button" class="btn btn-secondary btn-sm" onclick="window.openDirectSlotUploadModal('${p.regNo}', '${deleteKey}')" title="Replace / Re-upload Document" style="padding: 0.25rem 0.5rem; font-size: 0.8rem;">
              <i class="fas fa-arrow-up-from-bracket text-primary"></i> Replace
            </button>
          ` : ''}
          ${canDeletePhdDocs && deleteKey ? `
            <button type="button" class="btn btn-danger btn-sm" onclick="window.deleteScholarDocument('${deleteKey}')" title="Delete Document" style="padding: 0.25rem 0.5rem; font-size: 0.8rem;">
              <i class="fas fa-trash"></i> Delete
            </button>
          ` : ''}
        </div>
      `;
    };

    switch (tab) {
      case 'profile': {
        const guideDoc = getVaultDoc('guideLetter');
        const modifications = Array.isArray(p.modifications) ? p.modifications : [];

        return `
          <div class="flex flex-wrap gap-3 animate-fade-in">
            <!-- Student Information Card -->
            <div class="flex-column gap-2" style="flex: 1.2; min-width: 320px;">
              <div class="flex justify-between align-center" style="border-bottom: 1px solid var(--border); padding-bottom: 0.25rem;">
                <h4 style="color: var(--primary); margin: 0;">Student Information</h4>
                ${canEditPhd ? `
                  <button id="edit-scholar-info-btn" class="btn btn-outline-primary btn-sm">
                    <i class="fas fa-pen-to-square"></i> Edit Profile
                  </button>
                ` : ''}
              </div>
              <div style="font-size: 0.95rem; display: grid; grid-template-columns: 160px 1fr; gap: 0.6rem; padding: 0.6rem 0;">
                ${p.name ? `<span class="text-muted">Student Name:</span> <strong>${p.name}</strong>` : ''}
                ${p.regNo ? `<span class="text-muted">Registration Number:</span> <strong style="font-family: monospace; color: var(--primary);">${p.regNo}</strong>` : ''}
                ${p.designation ? `<span class="text-muted">Designation:</span> <span class="badge badge-info">${p.designation}</span>` : ''}
                ${p.specialization ? `<span class="text-muted">Specialization:</span> <strong>${p.specialization}</strong>` : ''}
                ${(p.courseName || p.programme) ? `<span class="text-muted">Course:</span> <strong>${p.courseName || p.programme}</strong>` : ''}
                ${p.phdType ? `<span class="text-muted">Type:</span> <span>${p.phdType}</span>` : ''}
                ${p.mobile ? `<span class="text-muted">Contact:</span> <span>${p.mobile}</span>` : ''}
                ${p.guideAllocationDate ? `<span class="text-muted">Guide Allocation Date:</span> <span>${p.guideAllocationDate}</span>` : ''}
                ${(p.admissionYear || p.batch || p.admissionDate) ? `<span class="text-muted">Year of Admission:</span> <strong>${p.admissionYear || p.batch || p.admissionDate.substring(0, 4)}</strong>` : ''}
                ${p.admissionDate ? `<span class="text-muted">Admission Date:</span> <span>${p.admissionDate}</span>` : ''}
                ${canViewPhdSupervisors && (p.supervisor || p.racSupervisor) ? `<span class="text-muted">Supervisor Name:</span> <strong class="text-primary">${p.supervisor || p.racSupervisor}</strong>` : ''}
                ${canViewPhdSupervisors && p.coSupervisor ? `<span class="text-muted">Co-Supervisor:</span> <span>${p.coSupervisor}</span>` : ''}
                ${p.department ? `<span class="text-muted">Department / School:</span> <span>${p.department}</span>` : ''}
                ${(p.researchTopic || p.thesisTitle) ? `<span class="text-muted">Research Topic:</span> <strong>${p.researchTopic || p.thesisTitle}</strong>` : ''}
                <span class="text-muted">Academic Status:</span> 
                <span>
                  <span class="badge ${p.status === 'completed' ? 'badge-success' : 'badge-primary'}">
                    ${p.status === 'completed' ? 'Pass-Out (Completed)' : 'Present Student (Active)'}
                  </span>
                </span>
              </div>

              ${canViewPhdSupervisors ? `
                <!-- Supervisor Allocation Letter Card -->
                <div style="margin-top: 0.5rem; background-color: var(--surface); padding: 0.85rem; border-radius: var(--radius-sm); border: 1px solid var(--border);">
                  <div class="flex justify-between align-center flex-wrap gap-2" style="margin-bottom: 0.5rem;">
                    <strong style="color: var(--text);"><i class="fas fa-file-signature text-primary"></i> Research Supervisor Allocation Letter:</strong>
                    ${guideDoc ? `<span class="text-muted" style="font-size: 0.78rem;">${guideDoc.name}</span>` : ''}
                  </div>
                  ${renderDocActions(guideDoc, `Guide_Allocation_${p.regNo}.pdf`, 'guideLetter')}
                </div>
              ` : ''}
            </div>

            <!-- Modifications History Log Card -->
            <div class="flex-column gap-2" style="flex: 1.3; min-width: 340px;">
              <div class="flex justify-between align-center" style="border-bottom: 1px solid var(--border); padding-bottom: 0.25rem;">
                <h4 style="color: var(--primary); margin: 0;"><i class="fas fa-clock-rotate-left"></i> Modifications & Changes Log</h4>
                ${canEditPhd ? `
                  <button id="add-modification-entry-btn" class="btn btn-secondary btn-sm">
                    <i class="fas fa-plus"></i> Add Note
                  </button>
                ` : ''}
              </div>
              <p class="text-muted" style="font-size: 0.82rem; margin: 0.2rem 0;">A permanent chronological audit log tracking every official modification, committee reconstitution, and academic status change.</p>

              <div class="table-container" style="max-height: 380px; overflow-y: auto;">
                <table class="data-table" style="font-size: 0.85rem;">
                  <thead>
                    <tr>
                      <th style="width: 100px;">Date</th>
                      <th style="width: 120px;">Type</th>
                      <th>Modification Details</th>
                      <th style="width: 110px;">Changed By</th>
                    </tr>
                  </thead>
                  <tbody>
                    ${modifications.length === 0 ? `
                      <tr><td colspan="4" class="text-center text-muted" style="padding: 1.5rem;">No modifications recorded yet. Any supervisor, committee, or milestone update will appear here.</td></tr>
                    ` : modifications.map(m => `
                      <tr>
                        <td style="white-space: nowrap; font-weight: 600;">${m.date || (m.timestamp ? m.timestamp.split('T')[0] : '-')}</td>
                        <td>
                          <span class="badge ${m.type.includes('REVISE') || m.type.includes('UPDATE') ? 'badge-warning' : m.type.includes('GRADUATION') ? 'badge-success' : 'badge-info'}" style="font-size: 0.72rem; padding: 0.15rem 0.4rem;">
                            ${m.type.replace(/_/g, ' ')}
                          </span>
                        </td>
                        <td style="line-height: 1.35;">${m.description}</td>
                        <td class="text-muted" style="font-size: 0.8rem;">${m.modifiedBy || 'System'}</td>
                      </tr>
                    `).join('')}
                  </tbody>
                </table>
              </div>
            </div>
          </div>
        `;
      }

      case 'rac': {
        if (!canViewPhdSupervisors) {
          return `<div class="panel text-center text-muted" style="padding:2rem;"><i class="fas fa-lock"></i> Supervisor & RGC Committee viewing permission is disabled for your account.</div>`;
        }
        const racDoc = getVaultDoc('racCommitteeOrder');
        const revisedDoc = getVaultDoc('revisedCommitteeOrder');
        const hasMembers = !!(p.racMember1 || p.racMember2 || p.racMember3 || p.racMember4 || p.racMember5 || p.racExternal || (p.racMembers && p.racMembers.length > 0));
        const committeeHistory = Array.isArray(p.committeeHistory) ? p.committeeHistory : [];

        return `
          <div class="flex-column gap-3 animate-fade-in">
            <!-- Current Active Committee -->
            <div class="flex-column gap-2">
              <div class="flex justify-between align-center flex-wrap gap-2" style="border-bottom: 1px solid var(--border); padding-bottom: 0.5rem;">
                <div>
                  <h4 style="color: var(--primary); margin: 0;">Research Supervisor & Committee Allocation Letter (Current Record)</h4>
                  ${(p.courseName || p.programme) ? `<div class="text-muted" style="font-size: 0.82rem; margin-top: 0.2rem;">Course: <strong>${p.courseName || p.programme}</strong></div>` : ''}
                </div>
                <div class="flex gap-2 align-center">
                  ${canEditPhd ? `
                    <button id="record-rgc-revision-btn" class="btn btn-secondary btn-sm" style="background: linear-gradient(135deg, rgba(147, 51, 234, 0.1), rgba(79, 70, 229, 0.1)); border: 1.5px solid #9333ea; color: #9333ea; font-weight: 600;">
                      <i class="fas fa-rotate"></i> Record Committee Revision
                    </button>
                    <button id="edit-rgc-members-btn" class="btn btn-primary btn-sm">
                      <i class="fas fa-user-pen"></i> Edit Members
                    </button>
                  ` : ''}
                </div>
              </div>

              <!-- Active Members Table -->
              <div class="table-container" style="margin: 0.5rem 0;">
                <table class="data-table" style="font-size: 0.9rem;">
                  <thead>
                    <tr>
                      <th style="width: 35%;">Committee Position</th>
                      <th>Nominee / Member Name</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr>
                      <td><strong>Supervisor (Convener)</strong></td>
                      <td class="font-semibold text-primary">${p.racSupervisor || p.supervisor || '<span class="text-muted">-</span>'}</td>
                    </tr>
                    ${(p.coSupervisor && p.coSupervisor.trim()) ? `
                      <tr>
                        <td><strong>Co-Supervisor</strong></td>
                        <td>${p.coSupervisor}</td>
                      </tr>
                    ` : ''}
                    ${(p.racChairman && p.racChairman.trim() && p.racChairman !== (p.racSupervisor || p.supervisor)) ? `
                      <tr>
                        <td><strong>Committee Chairperson</strong></td>
                        <td>${p.racChairman}</td>
                      </tr>
                    ` : ''}
                    ${hasMembers ? `
                      <tr>
                        <td><strong>RGC Member 1</strong></td>
                        <td>${p.racMember1 ? `<strong>${p.racMember1}</strong>` : '<span class="text-muted" style="font-style:italic;">Not detected yet</span>'}</td>
                      </tr>
                      <tr>
                        <td><strong>RGC Member 2</strong></td>
                        <td>${p.racMember2 ? `<strong>${p.racMember2}</strong>` : '<span class="text-muted" style="font-style:italic;">Not detected yet</span>'}</td>
                      </tr>
                      ${p.racMember3 ? `
                        <tr>
                          <td><strong>RGC Member 3</strong></td>
                          <td><strong>${p.racMember3}</strong></td>
                        </tr>
                      ` : ''}
                      ${p.racMember4 ? `
                        <tr>
                          <td><strong>RGC Member 4</strong></td>
                          <td><strong>${p.racMember4}</strong></td>
                        </tr>
                      ` : ''}
                      ${p.racMember5 ? `
                        <tr>
                          <td><strong>RGC Member 5</strong></td>
                          <td><strong>${p.racMember5}</strong></td>
                        </tr>
                      ` : ''}
                      ${(p.racExternal && p.racExternal.trim()) ? `
                        <tr>
                          <td><strong>External Expert / Member</strong></td>
                          <td><strong>${p.racExternal}</strong></td>
                        </tr>
                      ` : ''}
                    ` : `
                      <tr>
                        <td colspan="2" class="text-muted" style="font-style:italic; background-color: rgba(46, 211, 183, 0.04); padding: 1rem;">
                          <i class="fas fa-info-circle text-primary"></i> No RGC members populated yet. Upload the Committee Order Document to auto-populate.
                        </td>
                      </tr>
                    `}
                  </tbody>
                </table>
              </div>

              <!-- Official Notification & Active Order Document -->
              <div style="background: linear-gradient(135deg, rgba(46, 211, 183, 0.08), rgba(26, 186, 255, 0.08)); border: 1px solid rgba(46, 211, 183, 0.25); border-radius: var(--radius-sm); padding: 0.85rem 1rem; margin: 0.5rem 0;">
                <div style="font-weight: 700; color: var(--primary); font-size: 0.9rem; display: flex; align-items: center; gap: 0.4rem;">
                  <i class="fas fa-file-signature"></i> Active Committee Order & Notification Details
                </div>
                <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 0.6rem; margin-top: 0.5rem; font-size: 0.85rem;">
                  <div><span class="text-muted">Order / Notification Ref No:</span> <strong style="font-family: monospace;">${p.orderNumber || '-'}</strong></div>
                  <div><span class="text-muted">Allocation Date:</span> <strong>${p.guideAllocationDate || '-'}</strong></div>
                  ${(p.courseName || p.programme) ? `<div><span class="text-muted">Course Name:</span> <strong>${p.courseName || p.programme}</strong></div>` : ''}
                </div>
                ${p.rgcRevisionNote ? `
                  <div style="margin-top: 0.5rem; padding-top: 0.4rem; border-top: 1px dashed rgba(46, 211, 183, 0.3); font-size: 0.83rem; color: var(--text);">
                    <i class="fas fa-rotate text-primary"></i> <strong>Revision Note:</strong> ${p.rgcRevisionNote}
                  </div>
                ` : ''}

                <div style="margin-top: 0.75rem; padding-top: 0.75rem; border-top: 1px solid rgba(46, 211, 183, 0.2);" class="flex justify-between align-center flex-wrap gap-2">
                  <span style="font-weight: 600; font-size: 0.85rem;"><i class="fas fa-file-pdf text-danger"></i> 1. Active Committee Order Document:</span>
                  ${renderDocActions(racDoc, `RGC_Order_${p.regNo}.pdf`, 'racCommitteeOrder')}
                </div>

                <div style="margin-top: 0.5rem; padding-top: 0.5rem; border-top: 1px dashed rgba(46, 211, 183, 0.2);" class="flex justify-between align-center flex-wrap gap-2">
                  <span style="font-weight: 600; font-size: 0.85rem;"><i class="fas fa-file-signature text-primary"></i> 2. Revised Supervisor & Committee Allocation Letter:</span>
                  ${renderDocActions(revisedDoc, `Revised_RGC_Order_${p.regNo}.pdf`, 'revisedCommitteeOrder')}
                </div>
              </div>
            </div>

            <!-- Revised Supervisor & Committee Allocation Letter: Previous Records History -->
            <div class="flex-column gap-2" style="margin-top: 1rem; border-top: 1px solid var(--border); padding-top: 1rem;">
              <div class="flex justify-between align-center flex-wrap gap-2">
                <div>
                  <h4 style="color: var(--primary); margin: 0;"><i class="fas fa-history"></i> Revised Allocation History (Previous Committee Records)</h4>
                  <p class="text-muted" style="font-size: 0.82rem; margin-top: 0.2rem;">Previous RGC committee records are preserved permanently when any revision occurs.</p>
                </div>
              </div>

              <div class="table-container">
                <table class="data-table" style="font-size: 0.85rem;">
                  <thead>
                    <tr>
                      <th style="width: 130px;">Order Ref No</th>
                      <th style="width: 100px;">Allocation Date</th>
                      <th style="width: 140px;">Previous Supervisor</th>
                      <th>Previous Committee Members</th>
                      <th>Revision Note / Reason</th>
                      <th style="width: 240px;">Archived Order Document</th>
                    </tr>
                  </thead>
                  <tbody>
                    ${committeeHistory.length === 0 ? `
                      <tr><td colspan="6" class="text-center text-muted" style="padding: 1.5rem;">No previous revisions on record. The above committee is the initial allocation.</td></tr>
                    ` : committeeHistory.map((hist, hIdx) => {
                      const histDocKey = hist.fileBase64 ? window.cacheDoc(hist.fileBase64, hist.fileName || 'Previous_Order.pdf') : null;
                      return `
                      <tr>
                        <td style="font-family: monospace; font-weight: 600;">${hist.orderNumber || '-'}</td>
                        <td>${hist.allocationDate || '-'}</td>
                        <td class="font-semibold">${hist.supervisor || '-'} ${hist.coSupervisor ? `(Co: ${hist.coSupervisor})` : ''}</td>
                        <td>${Array.isArray(hist.members) ? hist.members.join(', ') : '-'}</td>
                        <td class="text-muted" style="font-size: 0.82rem;">${hist.note || 'Archived on revision.'}</td>
                        <td>
                          ${histDocKey ? `
                            <div class="flex gap-1 align-center flex-wrap">
                              <button type="button" class="btn btn-secondary btn-sm" onclick="window.viewDocByKey('${histDocKey}')" title="View" style="padding: 0.2rem 0.4rem; font-size: 0.78rem;">
                                <i class="fas fa-eye text-primary"></i> View
                              </button>
                              ${canDownloadPhdDocs ? `
                                <button type="button" class="btn btn-secondary btn-sm" onclick="window.downloadDocByKey('${histDocKey}')" title="Download" style="padding: 0.2rem 0.4rem; font-size: 0.78rem;">
                                  <i class="fas fa-download"></i> Download
                                </button>
                              ` : ''}
                              ${canPrintPhdDocs ? `
                                <button type="button" class="btn btn-secondary btn-sm" onclick="window.printDocByKey('${histDocKey}')" title="Print" style="padding: 0.2rem 0.4rem; font-size: 0.78rem;">
                                  <i class="fas fa-print"></i> Print
                                </button>
                              ` : ''}
                              ${canDeletePhdDocs ? `
                                <button type="button" class="btn btn-danger btn-sm" onclick="window.deleteArchivedCommitteeDoc(${hIdx})" title="Delete" style="padding: 0.2rem 0.4rem; font-size: 0.78rem;">
                                  <i class="fas fa-trash"></i> Delete
                                </button>
                              ` : ''}
                            </div>
                          ` : `<span class="text-muted" style="font-size: 0.8rem; font-style: italic;">No document attached</span>`}
                        </td>
                      </tr>
                    `;
                    }).join('')}
                  </tbody>
                </table>
              </div>
            </div>
          </div>
        `;
      }

      case 'dates': {
        // Retrieve all milestone documents
        const synNoticeDoc = getVaultDoc('synopsisNotice');
        const synSubDoc = getVaultDoc('synopsisSubmission');
        const synAppDoc = getVaultDoc('synopsisApproval');

        const preNoticeDoc = getVaultDoc('preThesisNotice');
        const preSubDoc = getVaultDoc('preThesisSubmission');
        const preAppDoc = getVaultDoc('preThesisApproval');

        const finalNoticeDoc = getVaultDoc('finalThesisNotice');
        const finalSubDoc = getVaultDoc('finalThesisSubmission');
        const plagDoc = getVaultDoc('plagiarismReport');
        const feeDoc = getVaultDoc('feeReceipt');
        const finalAppDoc = getVaultDoc('finalThesisApproval');
        const noDuesDoc = getVaultDoc('noDues');

        return `
          <div class="flex-column gap-3 animate-fade-in">
            <div class="flex justify-between align-center flex-wrap gap-2" style="border-bottom: 1px solid var(--border); padding-bottom: 0.5rem;">
              <div>
                <h4 style="color: var(--primary); margin: 0;">PhD Academic Lifecycle, Milestones & Approvals</h4>
                <p class="text-muted" style="font-size: 0.82rem; margin-top: 0.2rem;">Complete systematic tracking of all 13 milestone requirements from Synopsis through Final Defense and Graduation.</p>
              </div>
              <div class="flex gap-2">
                <span class="badge ${p.status === 'completed' ? 'badge-success' : 'badge-primary'}" style="font-size: 0.85rem; padding: 0.4rem 0.8rem;">
                  <i class="${p.status === 'completed' ? 'fas fa-graduation-cap' : 'fas fa-book-open-reader'}"></i>
                  ${p.status === 'completed' ? 'Pass-Out Completed' : 'Present Student In-Progress'}
                </span>
              </div>
            </div>

            <!-- Stage 1: Synopsis Stage -->
            <div style="background: var(--surface); border: 1px solid var(--border); border-radius: var(--radius-md); padding: 1.25rem;">
              <h5 style="color: var(--primary); border-left: 3px solid var(--primary); padding-left: 0.5rem; margin-bottom: 1rem;">
                <i class="fas fa-file-lines"></i> Phase 1: Synopsis Stage (Notice, Forwarding & Dean Approval)
              </h5>

              <div class="dashboard-grid" style="grid-template-columns: repeat(auto-fit, minmax(300px, 1fr)); gap: 1rem;">
                <!-- Requirement 3: Synopsis Viva Notice -->
                <div style="background: var(--background); border: 1px solid var(--border); border-radius: var(--radius-sm); padding: 1rem;">
                  <div style="font-weight: 700; color: var(--text); font-size: 0.95rem; margin-bottom: 0.5rem;">
                    <i class="fas fa-bullhorn text-primary"></i> 3. Synopsis Viva Notice
                  </div>
                  <div style="font-size: 0.88rem; display: grid; grid-template-columns: 110px 1fr; gap: 0.4rem; margin-bottom: 0.75rem;">
                    <span class="text-muted">Viva Date:</span> <strong>${p.synopsisVivaDate || p.synopsisPresentationDate || '-'}</strong>
                    <span class="text-muted">Viva Time:</span> <strong>${p.synopsisVivaTime || p.vivaTime || '-'}</strong>
                    <span class="text-muted">Mode:</span> 
                    <span>
                      <span class="badge ${p.synopsisVivaMode === 'Online' ? 'badge-info' : p.synopsisVivaMode === 'Hybrid' ? 'badge-warning' : 'badge-secondary'}">
                        ${p.synopsisVivaMode || 'Offline'}
                      </span>
                    </span>
                  </div>
                  ${renderDocActions(synNoticeDoc, `Synopsis_Notice_${p.regNo}.pdf`, 'synopsisNotice')}
                </div>

                <!-- Requirement 4: Synopsis Forwarding Letter -->
                <div style="background: var(--background); border: 1px solid var(--border); border-radius: var(--radius-sm); padding: 1rem;">
                  <div style="font-weight: 700; color: var(--text); font-size: 0.95rem; margin-bottom: 0.5rem;">
                    <i class="fas fa-paper-plane text-primary"></i> 4. Synopsis Forwarding Letter
                  </div>
                  <div style="font-size: 0.88rem; display: grid; grid-template-columns: 130px 1fr; gap: 0.4rem; margin-bottom: 0.75rem;">
                    <span class="text-muted">Forwarding Date:</span> <strong>${p.synopsisForwardingDate || p.synopsisSubmissionDate || '-'}</strong>
                    <span class="text-muted">Student Info:</span> <span>${p.name} (${p.regNo})</span>
                  </div>
                  ${renderDocActions(synSubDoc, `Synopsis_Forwarding_${p.regNo}.pdf`, 'synopsisSubmission')}
                </div>

                <!-- Requirement 5: Synopsis Approval Letter -->
                <div style="background: var(--background); border: 1px solid var(--border); border-radius: var(--radius-sm); padding: 1rem;">
                  <div style="font-weight: 700; color: var(--text); font-size: 0.95rem; margin-bottom: 0.5rem;">
                    <i class="fas fa-stamp text-primary"></i> 5. Synopsis Approval Letter
                  </div>
                  <div style="font-size: 0.88rem; display: grid; grid-template-columns: 130px 1fr; gap: 0.4rem; margin-bottom: 0.75rem;">
                    <span class="text-muted">Issuing Authority:</span> <strong class="text-success"><i class="fas fa-award"></i> Dean Academics</strong>
                    <span class="text-muted">Approval Date:</span> <strong>${p.synopsisApprovalDate || '-'}</strong>
                    <span class="text-muted">Approval Ref No:</span> <strong style="font-family: monospace;">${p.synopsisApprovalRef || '-'}</strong>
                  </div>
                  ${renderDocActions(synAppDoc, `Synopsis_Approval_${p.regNo}.pdf`, 'synopsisApproval')}
                </div>
              </div>
            </div>

            <!-- Stage 2: Pre-Thesis Stage -->
            <div style="background: var(--surface); border: 1px solid var(--border); border-radius: var(--radius-md); padding: 1.25rem;">
              <h5 style="color: var(--primary); border-left: 3px solid var(--primary); padding-left: 0.5rem; margin-bottom: 1rem;">
                <i class="fas fa-file-contract"></i> Phase 2: Pre-Thesis Stage (Notice, Forwarding & Dean Approval)
              </h5>

              <div class="dashboard-grid" style="grid-template-columns: repeat(auto-fit, minmax(300px, 1fr)); gap: 1rem;">
                <!-- Requirement 7: Pre-Thesis Viva Notice -->
                <div style="background: var(--background); border: 1px solid var(--border); border-radius: var(--radius-sm); padding: 1rem;">
                  <div style="font-weight: 700; color: var(--text); font-size: 0.95rem; margin-bottom: 0.5rem;">
                    <i class="fas fa-bullhorn text-primary"></i> 7. Pre-Thesis Viva Notice
                  </div>
                  <div style="font-size: 0.88rem; display: grid; grid-template-columns: 110px 1fr; gap: 0.4rem; margin-bottom: 0.75rem;">
                    <span class="text-muted">Viva Date:</span> <strong>${p.preThesisVivaDate || p.preThesisDate || '-'}</strong>
                    <span class="text-muted">Viva Time:</span> <strong>${p.preThesisVivaTime || '-'}</strong>
                    <span class="text-muted">Mode:</span> 
                    <span>
                      <span class="badge ${p.preThesisVivaMode === 'Online' ? 'badge-info' : p.preThesisVivaMode === 'Hybrid' ? 'badge-warning' : 'badge-secondary'}">
                        ${p.preThesisVivaMode || 'Offline'}
                      </span>
                    </span>
                  </div>
                  ${renderDocActions(preNoticeDoc, `Pre_Thesis_Notice_${p.regNo}.pdf`, 'preThesisNotice')}
                </div>

                <!-- Requirement 8: Pre-Thesis Forwarding Letter -->
                <div style="background: var(--background); border: 1px solid var(--border); border-radius: var(--radius-sm); padding: 1rem;">
                  <div style="font-weight: 700; color: var(--text); font-size: 0.95rem; margin-bottom: 0.5rem;">
                    <i class="fas fa-paper-plane text-primary"></i> 8. Pre-Thesis Submission Forwarding Letter
                  </div>
                  <div style="font-size: 0.88rem; display: grid; grid-template-columns: 130px 1fr; gap: 0.4rem; margin-bottom: 0.75rem;">
                    <span class="text-muted">Forwarding Date:</span> <strong>${p.preThesisForwardingDate || p.preThesisSubmissionDate || '-'}</strong>
                    <span class="text-muted">Student Info:</span> <span>${p.name} (${p.regNo})</span>
                  </div>
                  ${renderDocActions(preSubDoc, `Pre_Thesis_Forwarding_${p.regNo}.pdf`, 'preThesisSubmission')}
                </div>

                <!-- Requirement 9: Pre-Thesis Approval Letter -->
                <div style="background: var(--background); border: 1px solid var(--border); border-radius: var(--radius-sm); padding: 1rem;">
                  <div style="font-weight: 700; color: var(--text); font-size: 0.95rem; margin-bottom: 0.5rem;">
                    <i class="fas fa-stamp text-primary"></i> 9. Pre-Thesis Approval Letter
                  </div>
                  <div style="font-size: 0.88rem; display: grid; grid-template-columns: 130px 1fr; gap: 0.4rem; margin-bottom: 0.75rem;">
                    <span class="text-muted">Issuing Authority:</span> <strong class="text-success"><i class="fas fa-award"></i> Dean Academics</strong>
                    <span class="text-muted">Approval Date:</span> <strong>${p.preThesisApprovalDate || '-'}</strong>
                    <span class="text-muted">Approval Ref No:</span> <strong style="font-family: monospace;">${p.preThesisApprovalRef || '-'}</strong>
                  </div>
                  ${renderDocActions(preAppDoc, `Pre_Thesis_Approval_${p.regNo}.pdf`, 'preThesisApproval')}
                </div>
              </div>
            </div>

            <!-- Stage 3: Final Thesis & Defense Stage -->
            <div style="background: var(--surface); border: 1px solid var(--border); border-radius: var(--radius-md); padding: 1.25rem;">
              <h5 style="color: var(--primary); border-left: 3px solid var(--primary); padding-left: 0.5rem; margin-bottom: 1rem;">
                <i class="fas fa-graduation-cap"></i> Phase 3: Final Thesis Defense, Approvals & Graduation
              </h5>

              <div class="dashboard-grid" style="grid-template-columns: repeat(auto-fit, minmax(280px, 1fr)); gap: 1rem;">
                <!-- Requirement 10: Final Viva Notice -->
                <div style="background: var(--background); border: 1px solid var(--border); border-radius: var(--radius-sm); padding: 1rem;">
                  <div style="font-weight: 700; color: var(--text); font-size: 0.95rem; margin-bottom: 0.5rem;">
                    <i class="fas fa-bullhorn text-primary"></i> 10. Final Viva Notice
                  </div>
                  <div style="font-size: 0.88rem; display: grid; grid-template-columns: 100px 1fr; gap: 0.4rem; margin-bottom: 0.75rem;">
                    <span class="text-muted">Viva Date:</span> <strong>${p.finalVivaDate || p.vivaDate || '-'}</strong>
                    <span class="text-muted">Viva Time:</span> <strong>${p.finalVivaTime || '-'}</strong>
                    <span class="text-muted">Mode:</span> 
                    <span>
                      <span class="badge ${p.finalVivaMode === 'Online' ? 'badge-info' : p.finalVivaMode === 'Hybrid' ? 'badge-warning' : 'badge-secondary'}">
                        ${p.finalVivaMode || 'Offline'}
                      </span>
                    </span>
                  </div>
                  ${renderDocActions(finalNoticeDoc, `Final_Viva_Notice_${p.regNo}.pdf`, 'finalThesisNotice')}
                </div>

                <!-- Requirement 11: Thesis Submission Forwarding Letter -->
                <div style="background: var(--background); border: 1px solid var(--border); border-radius: var(--radius-sm); padding: 1rem;">
                  <div style="font-weight: 700; color: var(--text); font-size: 0.95rem; margin-bottom: 0.5rem;">
                    <i class="fas fa-paper-plane text-primary"></i> 11. Thesis Submission Forwarding Letter
                  </div>
                  <div style="font-size: 0.88rem; display: grid; grid-template-columns: 120px 1fr; gap: 0.4rem; margin-bottom: 0.75rem;">
                    <span class="text-muted">Forwarding Date:</span> <strong>${p.thesisForwardingDate || p.thesisSubmissionDate || '-'}</strong>
                    <span class="text-muted">Linked Files:</span> <span>Plagiarism & Fee Slip</span>
                  </div>
                  ${renderDocActions(finalSubDoc, `Thesis_Forwarding_${p.regNo}.pdf`, 'finalThesisSubmission')}
                </div>

                <!-- Requirement 12 Linked A: Plagiarism Report -->
                <div style="background: var(--background); border: 1px solid var(--border); border-radius: var(--radius-sm); padding: 1rem;">
                  <div style="font-weight: 700; color: var(--text); font-size: 0.95rem; margin-bottom: 0.5rem;">
                    <i class="fas fa-spell-check text-primary"></i> Plagiarism Report
                  </div>
                  <div style="font-size: 0.88rem; display: grid; grid-template-columns: 120px 1fr; gap: 0.4rem; margin-bottom: 0.75rem;">
                    <span class="text-muted">Similarity Index:</span> 
                    <span>
                      ${p.plagiarismPercent ? `<span class="badge ${parseFloat(p.plagiarismPercent) <= 10 ? 'badge-success' : 'badge-warning'} font-bold">${p.plagiarismPercent}</span>` : '<span class="text-muted">-</span>'}
                    </span>
                    <span class="text-muted">Report Date:</span> <span>${p.plagiarismDate || '-'}</span>
                  </div>
                  ${renderDocActions(plagDoc, `Plagiarism_Report_${p.regNo}.pdf`, 'plagiarismReport')}
                </div>

                <!-- Requirement 12 Linked B: Fee Slip -->
                <div style="background: var(--background); border: 1px solid var(--border); border-radius: var(--radius-sm); padding: 1rem;">
                  <div style="font-weight: 700; color: var(--text); font-size: 0.95rem; margin-bottom: 0.5rem;">
                    <i class="fas fa-receipt text-primary"></i> Fee Slip
                  </div>
                  <div style="font-size: 0.88rem; display: grid; grid-template-columns: 120px 1fr; gap: 0.4rem; margin-bottom: 0.75rem;">
                    <span class="text-muted">Receipt No:</span> <strong style="font-family: monospace;">${p.feeReceiptNo || '-'}</strong>
                    <span class="text-muted">Amount Paid:</span> <strong class="text-success">${p.feeAmountPaid || '-'}</strong>
                    <span class="text-muted">Receipt Date:</span> <span>${p.feeReceiptDate || '-'}</span>
                  </div>
                  ${renderDocActions(feeDoc, `Fee_Slip_${p.regNo}.pdf`, 'feeReceipt')}
                </div>

                <!-- Requirement 12: Thesis Approval Letter (Dean Academics) -->
                <div style="background: var(--background); border: 1px solid var(--border); border-radius: var(--radius-sm); padding: 1rem;">
                  <div style="font-weight: 700; color: var(--text); font-size: 0.95rem; margin-bottom: 0.5rem;">
                    <i class="fas fa-award text-primary"></i> 12. Thesis Approval Letter
                  </div>
                  <div style="font-size: 0.88rem; display: grid; grid-template-columns: 130px 1fr; gap: 0.4rem; margin-bottom: 0.75rem;">
                    <span class="text-muted">Issuing Authority:</span> <strong class="text-success"><i class="fas fa-award"></i> Dean Academics</strong>
                    <span class="text-muted">Degree Award Date:</span> <strong class="text-success">${p.degreeAwardDate || '-'}</strong>
                    <span class="text-muted">Approval Ref No:</span> <strong style="font-family: monospace;">${p.thesisApprovalRef || '-'}</strong>
                  </div>
                  ${renderDocActions(finalAppDoc, `Thesis_Approval_${p.regNo}.pdf`, 'finalThesisApproval')}
                </div>

                <!-- Requirement 13: No Dues Slip -->
                <div style="background: var(--background); border: 1px solid var(--border); border-radius: var(--radius-sm); padding: 1rem;">
                  <div style="font-weight: 700; color: var(--text); font-size: 0.95rem; margin-bottom: 0.5rem;">
                    <i class="fas fa-file-circle-check text-primary"></i> 13. No Dues Slip
                  </div>
                  <div style="font-size: 0.88rem; display: grid; grid-template-columns: 120px 1fr; gap: 0.4rem; margin-bottom: 0.75rem;">
                    <span class="text-muted">Status:</span> 
                    <span>
                      ${(p.noDuesCleared || noDuesDoc) ? `<span class="badge badge-success font-bold"><i class="fas fa-check"></i> Cleared</span>` : `<span class="badge badge-warning">Pending</span>`}
                    </span>
                    <span class="text-muted">Clearance Ref:</span> <span>${p.noDuesRef || 'Institutional Clearance'}</span>
                  </div>
                  ${renderDocActions(noDuesDoc, `No_Dues_${p.regNo}.pdf`, 'noDues')}
                </div>
              </div>
            </div>

            <!-- Pass-Out Management Summary & Policy Statement -->
            <div style="background: rgba(16, 185, 129, 0.06); border: 1px solid #10b981; border-radius: var(--radius-md); padding: 1rem 1.25rem;">
              <div class="flex justify-between align-center flex-wrap gap-2">
                <div class="flex align-center gap-3">
                  <div style="width: 40px; height: 40px; border-radius: 50%; background: #10b981; color: white; display: flex; align-items: center; justify-content: center; font-size: 1.2rem; flex-shrink: 0;">
                    <i class="fas fa-shield-halved"></i>
                  </div>
                  <div>
                    <div style="font-weight: 700; color: var(--text);">Pass-Out Management & Permanent Record Guarantee</div>
                    <div class="text-muted" style="font-size: 0.83rem; margin-top: 0.15rem;">
                      When all 13 PhD requirements are completed, this scholar is moved to the Pass-Out List. Complete profile details, semester logs, and all uploaded documents remain permanently preserved and accessible in the Pass-Out List. No student record is ever automatically deleted.
                    </div>
                  </div>
                </div>
              </div>
            </div>

          </div>
        `;
      }

      case 'progress': {
        if (!canViewPhdProgress) {
          return `<div class="panel text-center text-muted" style="padding:2rem;"><i class="fas fa-lock"></i> Progress Reports viewing permission is disabled for your account.</div>`;
        }
        const progressReports = Array.isArray(p.progressReports) ? p.progressReports : [];
        const progressNoticeDoc = getVaultDoc('progressReportNotice');
        
        // Define full 8-semester cycle view
        const standardSemesters = ['1', '2', '3', '4', '5', '6', '7', '8'];
        const semesterData = standardSemesters.map(semNum => {
          const found = progressReports.find(pr => String(pr.semester) === String(semNum));
          if (found) {
            return {
              semester: semNum,
              status: (found.status === 'Submitted' || found.status === 'approved') ? 'Submitted' : 'Not Submitted',
              submissionDate: found.submissionDate || '-',
              remarks: found.remarks || '-',
              file: found.file || null,
              id: found.id
            };
          }
          return {
            semester: semNum,
            status: 'Not Submitted',
            submissionDate: '-',
            remarks: 'Pending report submission',
            file: null,
            id: null
          };
        });

        // Add any additional semesters beyond 8 if recorded
        progressReports.forEach(pr => {
          if (!standardSemesters.includes(String(pr.semester))) {
            semesterData.push({
              semester: pr.semester,
              status: (pr.status === 'Submitted' || pr.status === 'approved') ? 'Submitted' : 'Not Submitted',
              submissionDate: pr.submissionDate || '-',
              remarks: pr.remarks || '-',
              file: pr.file || null,
              id: pr.id
            });
          }
        });

        return `
          <div class="flex-column gap-3 animate-fade-in">
            <div class="flex justify-between align-center flex-wrap gap-2" style="border-bottom: 1px solid var(--border); padding-bottom: 0.5rem;">
              <div>
                <h4 style="color: var(--primary); margin: 0;">Progress Report Tracker (Semester-Wise)</h4>
                <p class="text-muted" style="font-size: 0.82rem; margin-top: 0.2rem;">
                  Every semester progress report record is tracked with status: <strong>Submitted</strong> or <strong>Not Submitted</strong>.
                </p>
              </div>
              <div class="flex gap-2 align-center flex-wrap">
                ${canUploadPhdDocs ? `
                  <button id="upload-progress-notice-btn" class="btn btn-secondary btn-sm" style="background: linear-gradient(135deg, rgba(147, 51, 234, 0.12), rgba(79, 70, 229, 0.12)); border: 1.5px solid #9333ea; color: #9333ea; font-weight: 600;">
                    <i class="fas fa-file-invoice"></i> Upload Progress Notice (Multi-Student)
                  </button>
                ` : ''}
                ${canEditPhd ? `
                  <button id="update-sem-status-btn" class="btn btn-primary btn-sm">
                    <i class="fas fa-pen-to-square"></i> Update Semester Status
                  </button>
                ` : ''}
              </div>
            </div>

            <!-- Official Progress Report Notice Document -->
            <div style="background: var(--surface); border: 1px solid var(--border); border-radius: var(--radius-md); padding: 1rem 1.25rem;">
              <div class="flex justify-between align-center flex-wrap gap-2">
                <div>
                  <div style="font-weight: 700; color: var(--text); font-size: 0.95rem;">
                    <i class="fas fa-bullhorn text-primary"></i> 6. Progress Report Notice (Every Semester)
                  </div>
                  <div class="text-muted" style="font-size: 0.82rem; margin-top: 0.15rem;">
                    Official departmental notification requiring submission of bi-annual / semester-wise progress reports.
                  </div>
                </div>
                <div>
                  ${renderDocActions(progressNoticeDoc, `Progress_Report_Notice_${p.regNo}.pdf`, 'progressReportNotice')}
                </div>
              </div>
            </div>

            <!-- Semester-wise Table -->
            <div class="table-container">
              <table class="data-table" style="font-size: 0.9rem;">
                <thead>
                  <tr>
                    <th style="width: 130px;">Semester</th>
                    <th style="width: 160px;">Submission Status</th>
                    <th style="width: 140px;">Date Submitted</th>
                    <th>Remarks / RGC Evaluation</th>
                    <th style="width: 240px;">Document Actions</th>
                    ${canEditPhd ? `<th style="width: 90px;" class="text-center">Action</th>` : ''}
                  </tr>
                </thead>
                <tbody>
                  ${semesterData.map(sd => {
                    const semDocKey = sd.file ? window.cacheDoc(sd.file, `Progress_Report_${p.regNo}_Sem_${sd.semester}.pdf`) : null;
                    return `
                    <tr style="${sd.status === 'Submitted' ? 'background-color: rgba(16, 185, 129, 0.03);' : ''}">
                      <td class="font-bold">Semester ${sd.semester}</td>
                      <td>
                        <span class="badge ${sd.status === 'Submitted' ? 'badge-success' : 'badge-warning'}" style="font-size: 0.82rem; padding: 0.25rem 0.6rem;">
                          <i class="${sd.status === 'Submitted' ? 'fas fa-check-circle' : 'fas fa-clock'}"></i>
                          ${sd.status}
                        </span>
                      </td>
                      <td>${sd.submissionDate}</td>
                      <td>
                        <span class="text-muted">${sd.remarks}</span>
                      </td>
                      <td>
                        ${semDocKey ? `
                          <div class="flex gap-1 align-center flex-wrap">
                            <button type="button" class="btn btn-secondary btn-sm" onclick="window.viewDocByKey('${semDocKey}')" title="View" style="padding: 0.2rem 0.4rem; font-size: 0.78rem;">
                              <i class="fas fa-eye text-primary"></i> View
                            </button>
                            ${canDownloadPhdDocs ? `
                              <button type="button" class="btn btn-secondary btn-sm" onclick="window.downloadDocByKey('${semDocKey}')" title="Download" style="padding: 0.2rem 0.4rem; font-size: 0.78rem;">
                                <i class="fas fa-download"></i> Download
                              </button>
                            ` : ''}
                            ${canPrintPhdDocs ? `
                              <button type="button" class="btn btn-secondary btn-sm" onclick="window.printDocByKey('${semDocKey}')" title="Print" style="padding: 0.2rem 0.4rem; font-size: 0.78rem;">
                                <i class="fas fa-print"></i> Print
                              </button>
                            ` : ''}
                            ${canDeletePhdDocs ? `
                              <button type="button" class="btn btn-danger btn-sm" onclick="window.deleteSemesterProgressDoc('${sd.semester}')" title="Delete File" style="padding: 0.2rem 0.4rem; font-size: 0.78rem;">
                                <i class="fas fa-trash"></i> Delete
                              </button>
                            ` : ''}
                          </div>
                        ` : `<span class="text-muted" style="font-size: 0.8rem; font-style: italic;">No report file</span>`}
                      </td>
                      ${canEditPhd ? `
                        <td class="text-center">
                          <button type="button" class="btn btn-secondary btn-sm" onclick="window.quickToggleSemesterStatus('${sd.semester}', '${sd.status === 'Submitted' ? 'Not Submitted' : 'Submitted'}')" title="Toggle Submitted / Not Submitted" style="padding: 0.2rem 0.4rem; font-size: 0.75rem;">
                            <i class="fas fa-rotate text-primary"></i> Toggle
                          </button>
                        </td>
                      ` : ''}
                    </tr>
                  `;
                  }).join('')}
                </tbody>
              </table>
            </div>
          </div>
        `;
      }

      case 'vault': {
        if (!canViewPhdVault) {
          return `<div class="panel text-center text-muted" style="padding:2rem;"><i class="fas fa-lock"></i> Student Vault viewing permission is disabled for your account.</div>`;
        }
        const renderVaultSlot = (key, label, fallbackName) => {
          const doc = getVaultDoc(key);
          return `
            <div class="widget-card flex justify-between align-center p-3 gap-2" style="background-color: var(--surface); border: 1px solid var(--border); border-radius: var(--radius-sm); margin-bottom: 0.5rem;">
              <div class="flex align-center gap-3" style="overflow: hidden;">
                <div class="widget-icon ${doc ? 'success' : 'secondary'}" style="width: 40px; height: 40px; border-radius: 50%; font-size: 1.1rem; flex-shrink: 0;">
                  <i class="${doc ? 'fas fa-file-pdf' : 'fas fa-file-arrow-up'}"></i>
                </div>
                <div class="flex-column" style="overflow: hidden;">
                  <span class="font-bold" style="font-size: 0.9rem; color: var(--text); overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">${label}</span>
                  <span class="text-muted" style="font-size: 0.78rem; margin-top: 0.15rem;">
                    ${doc ? `Uploaded: ${new Date(doc.uploadDate).toLocaleDateString()} (${doc.name})` : 'Pending Upload (Use Smart / Bulk Ingest)'}
                  </span>
                </div>
              </div>
              <div class="flex align-center flex-shrink-0">
                ${renderDocActions(doc, fallbackName, key)}
              </div>
            </div>
          `;
        };

        const marksRecords = p.phdMarks || [];
        const customDocs = [];
        if (Array.isArray(p.vaultFiles)) {
          p.vaultFiles.forEach((d, vIdx) => {
            if (hasDocPayload(d)) {
              customDocs.push({ ...d, _sourceType: 'vaultFiles', _sourceIdx: vIdx });
            }
          });
        }
        if (p.vault && hasDocPayload(p.vault.customDocument) && !customDocs.some(d => d.name === p.vault.customDocument.name && d.uploadDate === p.vault.customDocument.uploadDate)) {
          customDocs.unshift({ ...p.vault.customDocument, _sourceType: 'customDocument', _sourceIdx: 0 });
        }
        if (Array.isArray(p.documents)) {
          p.documents.forEach(d => {
            if (!hasDocPayload(d)) return;
            const t = String(d.slotKey || d.slot || d.docType || '').toLowerCase().trim();
            if (t === 'other' || t === 'other official document' || t === 'customdocument' || !t) {
              if (!customDocs.some(c => c.name === d.name && c.uploadDate === d.uploadDate)) {
                customDocs.push({ ...d, _sourceType: 'documents', _docId: d.docId || '' });
              }
            }
          });
        }

        return `
          <div class="flex-column gap-3 animate-fade-in">
            <div style="border-bottom: 1px solid var(--border); padding-bottom: 0.5rem; margin-bottom: 0.5rem;">
              <div class="flex justify-between align-center flex-wrap gap-2">
                <div>
                  <h4 style="color: var(--primary); margin: 0;"><i class="fas fa-vault"></i> Scholar Dedicated Document Vault</h4>
                  <p class="text-muted" style="font-size: 0.85rem; margin-top: 0.25rem;">
                    Secure, structured repository containing all 14 official PhD milestone document categories with 4 options (<strong>View</strong>, <strong>Download</strong>, <strong>Print</strong>, <strong>Delete</strong>).
                  </p>
                </div>
                <div class="flex gap-2">
                  <span class="badge badge-info"><i class="fas fa-lock"></i> Central Ingest Protected</span>
                </div>
              </div>
            </div>

            <div class="dashboard-grid" style="grid-template-columns: repeat(auto-fit, minmax(340px, 1fr)); gap: 1.5rem;">
              
              <!-- 1. Supervisor & Committee Allocation -->
              <div class="flex-column gap-2">
                <h5 style="color: var(--primary); border-left: 3px solid var(--primary); padding-left: 0.5rem; margin-bottom: 0.75rem;">
                  1. Supervisor & Committee Allocation
                </h5>
                ${renderVaultSlot('racCommitteeOrder', '1. Research Supervisor & Committee Allocation Letter', `Committee_Order_${p.regNo}.pdf`)}
                ${renderVaultSlot('revisedCommitteeOrder', '2. Revised Supervisor & Committee Allocation Letter', `Revised_Committee_Order_${p.regNo}.pdf`)}
              </div>

              <!-- 2. Synopsis Stage Documents -->
              <div class="flex-column gap-2">
                <h5 style="color: var(--primary); border-left: 3px solid var(--primary); padding-left: 0.5rem; margin-bottom: 0.75rem;">
                  2. Synopsis Stage Documents
                </h5>
                ${renderVaultSlot('synopsisNotice', '3. Synopsis Viva Notice', `Synopsis_Notice_${p.regNo}.pdf`)}
                ${renderVaultSlot('synopsisSubmission', '4. Synopsis Forwarding Letter', `Synopsis_Forwarding_${p.regNo}.pdf`)}
                ${renderVaultSlot('synopsisApproval', '5. Synopsis Approval Letter', `Synopsis_Approval_${p.regNo}.pdf`)}
              </div>

              <!-- 3. Progress & Pre-Thesis Documents -->
              <div class="flex-column gap-2">
                <h5 style="color: var(--primary); border-left: 3px solid var(--primary); padding-left: 0.5rem; margin-bottom: 0.75rem;">
                  3. Progress & Pre-Thesis Documents
                </h5>
                ${renderVaultSlot('progressReportNotice', '6. Progress Report Notice (Every Semester)', `Progress_Report_Notice_${p.regNo}.pdf`)}
                ${renderVaultSlot('preThesisNotice', '7. Pre-Thesis Viva Notice', `Pre_Thesis_Notice_${p.regNo}.pdf`)}
                ${renderVaultSlot('preThesisSubmission', '8. Pre-Thesis Submission Forwarding Letter', `Pre_Thesis_Forwarding_${p.regNo}.pdf`)}
                ${renderVaultSlot('preThesisApproval', '9. Pre-Thesis Approval Letter', `Pre_Thesis_Approval_${p.regNo}.pdf`)}
              </div>

              <!-- 4. Final Thesis & Approvals -->
              <div class="flex-column gap-2">
                <h5 style="color: var(--primary); border-left: 3px solid var(--primary); padding-left: 0.5rem; margin-bottom: 0.75rem;">
                  4. Final Thesis & Approvals
                </h5>
                ${renderVaultSlot('finalThesisNotice', '10. Final Viva Notice', `Final_Viva_Notice_${p.regNo}.pdf`)}
                ${renderVaultSlot('finalThesisSubmission', '11. Thesis Submission Forwarding Letter', `Thesis_Forwarding_${p.regNo}.pdf`)}
                ${renderVaultSlot('finalThesisApproval', '12. Thesis Approval Letter', `Thesis_Approval_${p.regNo}.pdf`)}
                ${renderVaultSlot('noDues', '13. No Dues Slip', `No_Dues_${p.regNo}.pdf`)}
                ${getVaultDoc('plagiarismReport') ? renderVaultSlot('plagiarismReport', 'Plagiarism Verification Report', `Plagiarism_Report_${p.regNo}.pdf`) : ''}
                ${getVaultDoc('feeReceipt') ? renderVaultSlot('feeReceipt', 'Tuition / Thesis Fee Slip', `Fee_Slip_${p.regNo}.pdf`) : ''}
              </div>

            </div>

            <!-- 5. Other & Additional Uploaded Documents (14. Other) -->
            <div style="margin-top: 1.5rem; border-top: 1px solid var(--border); padding-top: 1rem;">
              <div class="flex justify-between align-center flex-wrap gap-2" style="margin-bottom: 0.75rem;">
                <h5 style="color: var(--primary); margin: 0;">
                  <i class="fas fa-folder-open"></i> 14. Other & Additional Uploaded Documents
                </h5>
                <div class="flex gap-2 align-center">
                  <span class="text-muted" style="font-size: 0.8rem;">${customDocs.length} archived file(s)</span>
                  ${canUploadPhdDocs ? `
                    <button type="button" class="btn btn-outline-primary btn-sm" onclick="window.openDirectSlotUploadModal('${p.regNo}', 'customDocument')" style="font-size: 0.8rem; padding: 0.25rem 0.6rem;">
                      <i class="fas fa-plus"></i> Upload Document
                    </button>
                  ` : ''}
                </div>
              </div>
              <div class="table-container" style="max-height: 250px; overflow-y: auto;">
                <table class="data-table" style="font-size: 0.85rem; width: 100%;">
                  <thead>
                    <tr>
                      <th>Document Name</th>
                      <th>Category Tag</th>
                      <th>Uploaded On</th>
                      <th style="width: 240px;">Document Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    ${customDocs.length === 0 ? `
                      <tr><td colspan="4" class="text-center text-muted" style="padding: 1.25rem;">No additional or miscellaneous documents uploaded. Documents categorized as "Other" will be preserved and accessible here.</td></tr>
                    ` : customDocs.map((doc, idx) => {
                      const docKey = window.cacheDoc(doc.fileBase64 || doc.file || doc, doc.name || `Other_Doc_${idx + 1}.pdf`);
                      return `
                        <tr>
                          <td class="font-semibold"><i class="fas fa-file-pdf text-danger" style="margin-right: 0.35rem;"></i> ${doc.name || `Uploaded_Document_${idx + 1}.pdf`}</td>
                          <td><span class="badge badge-secondary">14. Other</span></td>
                          <td>${doc.uploadDate ? new Date(doc.uploadDate).toLocaleDateString() : '-'}</td>
                          <td>
                            <div class="flex gap-1 align-center flex-wrap">
                              <button type="button" class="btn btn-secondary btn-sm" onclick="window.viewDocByKey('${docKey}')" title="View" style="padding: 0.2rem 0.4rem; font-size: 0.78rem;">
                                <i class="fas fa-eye text-primary"></i> View
                              </button>
                              ${canDownloadPhdDocs ? `
                                <button type="button" class="btn btn-secondary btn-sm" onclick="window.downloadDocByKey('${docKey}')" title="Download" style="padding: 0.2rem 0.4rem; font-size: 0.78rem;">
                                  <i class="fas fa-download"></i> Download
                                </button>
                              ` : ''}
                              ${canPrintPhdDocs ? `
                                <button type="button" class="btn btn-secondary btn-sm" onclick="window.printDocByKey('${docKey}')" title="Print" style="padding: 0.2rem 0.4rem; font-size: 0.78rem;">
                                  <i class="fas fa-print"></i> Print
                                </button>
                              ` : ''}
                              ${canDeletePhdDocs ? `
                                <button type="button" class="btn btn-danger btn-sm" onclick="window.deleteCustomVaultDoc(${doc._sourceIdx !== undefined ? doc._sourceIdx : idx}, '${doc._sourceType || 'vaultFiles'}', '${doc._docId || ''}')" title="Delete File" style="padding: 0.2rem 0.4rem; font-size: 0.78rem;">
                                  <i class="fas fa-trash"></i> Delete
                                </button>
                              ` : ''}
                            </div>
                          </td>
                        </tr>
                      `;
                    }).join('')}
                  </tbody>
                </table>
              </div>
            </div>

            ${canViewPhdMarks ? `
              <!-- Coursework Marks Sheet Archives -->
              <div style="margin-top: 1.5rem; border-top: 1px solid var(--border); padding-top: 1rem;">
                <h5 style="color: var(--primary); margin-bottom: 0.75rem;"><i class="fas fa-file-lines"></i> Coursework & Marks Sheet Archives</h5>
                <div class="table-container" style="max-height: 250px; overflow-y: auto;">
                  <table class="data-table" style="font-size: 0.85rem; width: 100%;">
                    <thead>
                      <tr>
                        <th>Semester</th>
                        <th>Document Name</th>
                        <th>Upload Date</th>
                        <th style="width: 240px;">Document Actions</th>
                      </tr>
                    </thead>
                    <tbody>
                      ${marksRecords.length === 0 ? `
                        <tr><td colspan="4" class="text-center text-muted" style="padding: 1rem;">No coursework marks records uploaded yet.</td></tr>
                      ` : marksRecords.map(m => `
                        <tr>
                          <td class="font-semibold">Semester ${m.semester}</td>
                          <td>${m.name || 'Marks_Sheet.pdf'}</td>
                          <td>${new Date(m.uploadDate).toLocaleDateString()}</td>
                          <td>
                            ${renderDocActions(m, m.name || 'Marks_Sheet.pdf', null)}
                          </td>
                        </tr>
                      `).join('')}
                    </tbody>
                  </table>
                </div>
              </div>
            ` : ''}

          </div>
        `;
      }

      default:
        return '';
    }
  }

  // Render Student table rows for lists
  static renderStudentRows(students, type) {
    if (students.length === 0) {
      return `<tr><td colspan="${type === 'UG' ? 9 : 8}" class="text-center text-muted">No student profiles found.</td></tr>`;
    }

    return students.map(s => `
      <tr>
        <td class="font-semibold" style="font-family: monospace;">${s.regNo || ''}</td>
        ${type === 'UG' ? `<td style="font-family: monospace;">${s.rollNo || ''}</td>` : ''}
        <td>
          <div class="font-semibold">${s.name || ''}</div>
          ${s.email ? `<div class="text-muted" style="font-size: 0.8rem;">${s.email}</div>` : ''}
        </td>
        <td>${s.programme || ''}</td>
        <td>${s.semester !== undefined && s.semester !== '' ? s.semester : ''}</td>
        <td>${s.batch || ''}</td>
        <td>
          <span class="badge ${s.nocIssued === 'yes' ? 'badge-success' : 'badge-secondary'}">
            ${s.nocIssued === 'yes' ? `Issued (${s.nocNumber})` : 'Not Issued'}
          </span>
        </td>
        <td>
          <span class="badge ${s.status === 'active' ? 'badge-success' : s.status === 'archived' ? 'badge-info' : 'badge-danger'}">
            ${s.status}
          </span>
        </td>
        <td>
          <div class="flex gap-1">
            <button class="btn btn-secondary btn-sm manage-noc-btn" data-id="${s.regNo}">
              <i class="fas fa-file-invoice"></i> NOC
            </button>
            ${Auth.hasPermission('students.edit') ? `
              <button class="btn btn-secondary btn-sm edit-student-btn" data-id="${s.regNo}">
                <i class="fas fa-edit"></i>
              </button>
            ` : ''}
            ${Auth.hasPermission('students.delete') ? `
              <button class="btn btn-danger btn-sm delete-student-btn" data-id="${s.regNo}">
                <i class="fas fa-trash-alt"></i>
              </button>
            ` : ''}
          </div>
        </td>
      </tr>
    `).join('');
  }

  // Render Category based documents rows
  static renderDocRows(docs, category) {
    const list = category === 'All' ? docs : docs.filter(d => d.category === category);
    if (list.length === 0) {
      return `<tr><td colspan="6" class="text-center text-muted">No documents uploaded under this category.</td></tr>`;
    }

    return list.map(d => `
      <tr>
        <td class="font-semibold">${d.name}</td>
        <td><span class="badge badge-secondary">${d.category}</span></td>
        <td style="white-space: normal; max-width: 300px;">${d.description || '-'}</td>
        <td>${d.uploadedBy}</td>
        <td>${new Date(d.uploadDate).toLocaleDateString()}</td>
        <td>
          <div class="flex gap-1 align-center">
            ${d.fileBase64 ? `
              <button class="btn btn-secondary btn-sm" onclick="window.viewDocument('${d.fileBase64.replace(/'/g, "\\'")}', '${d.name.replace(/'/g, "\\'")}')" title="Show Document" style="padding: 0.3rem 0.45rem; min-width: 28px;">
                <i class="fas fa-eye"></i>
              </button>
              ${Auth.hasPermission('vault.print') ? `
                <button class="btn btn-secondary btn-sm" onclick="window.printDocument('${d.fileBase64.replace(/'/g, "\\'")}', '${d.name.replace(/'/g, "\\'")}')" title="Print Document" style="padding: 0.3rem 0.45rem; min-width: 28px;">
                  <i class="fas fa-print"></i>
                </button>
              ` : ''}
              ${Auth.hasPermission('vault.download') ? `
                <button class="btn btn-secondary btn-sm" onclick="window.downloadDocument('${d.fileBase64.replace(/'/g, "\\'")}', '${d.name.replace(/'/g, "\\'")}')" title="Download Document" style="padding: 0.3rem 0.45rem; min-width: 28px;">
                  <i class="fas fa-download"></i>
                </button>
              ` : ''}
            ` : '-'}
            ${Auth.hasPermission('vault.delete') ? `
              <button class="btn btn-danger btn-sm delete-dept-doc-btn" data-id="${d.docId}" style="padding: 0.3rem 0.45rem; min-width: 28px; margin-left: 0.5rem;">
                <i class="fas fa-trash-alt"></i>
              </button>
            ` : ''}
          </div>
        </td>
      </tr>
    `).join('');
  }

  // Generic Excel Import Wizard Modal
  static openExcelImportModal(moduleKey, appController) {
    const config = SCHEMAS[moduleKey];
    if (!config) return;

    const modal = document.getElementById('app-modal');
    const titleText = document.getElementById('modal-title-text');
    const bodyContent = document.getElementById('modal-body-content');

    titleText.innerText = `Excel Data Import - ${config.name}`;
    
    bodyContent.innerHTML = `
      <div class="flex flex-column gap-3 animate-fade-in">
        <div class="panel" style="background-color: var(--background); margin-bottom: 0;">
          <div class="flex justify-between align-center flex-wrap gap-2">
            <div>
              <h4 class="font-bold">Select Excel Spreadsheet (.xlsx)</h4>
              <p class="text-muted" style="font-size: 0.8rem; margin-top: 0.25rem;">
                Columns must map to the active directory schemas.
              </p>
              ${['ug_students', 'pg_students'].includes(moduleKey) ? `
                <div style="font-size: 0.8rem; color: var(--warning); margin-top: 0.35rem; line-height: 1.3;">
                  <i class="fas fa-exclamation-triangle"></i> <strong>Note:</strong> Columns are temporary. The final template will be generated once you provide your reference file.
                </div>
              ` : ''}
            </div>
            <button id="download-schema-template-btn" class="btn btn-secondary btn-sm">
              <i class="fas fa-file-download" style="color: #107c41;"></i> Download ${['ug_students', 'pg_students'].includes(moduleKey) ? 'Draft' : 'Sample'} Template
            </button>
          </div>

          <div class="form-group" style="margin-top: 1.25rem;">
            <input type="file" id="generic-excel-file-input" class="form-control" accept=".xlsx, .xls">
          </div>

          <div class="form-group" style="margin-top: 1rem;">
            <label class="form-label">Duplicate Row Resolution Strategy</label>
            <select id="duplicate-strategy-select" class="form-control" style="padding-left:1rem;">
              <option value="overwrite">Overwrite / Update existing records (Recommended)</option>
              <option value="skip">Skip duplicates (Ignore rows matching existing primary keys)</option>
            </select>
          </div>
        </div>

        <!-- Row wise log output details -->
        <div id="excel-validation-report-panel" class="d-none">
          <div id="excel-column-mapping-preview" style="margin-bottom: 1rem;"></div>
          <h4 style="margin-bottom: 0.5rem; border-bottom: 1px solid var(--border); padding-bottom: 0.25rem;"><i class="fas fa-clipboard-check" style="color: var(--primary);"></i> Row Validation Report</h4>
          
          <div class="table-container" style="max-height: 200px; overflow-y: auto;">
            <table class="data-table" style="font-size: 0.8rem;">
              <thead>
                <tr>
                  <th>Row</th>
                  <th>Primary Key ID</th>
                  <th>Status</th>
                  <th>Details</th>
                </tr>
              </thead>
              <tbody id="validation-report-tbody"></tbody>
            </table>
          </div>

          <div class="panel text-center" style="margin-top:1rem; padding:1rem; background-color: var(--background); margin-bottom:0;">
            <div class="flex justify-center gap-3 flex-wrap" style="font-size: 0.85rem;" id="validation-summary-grid"></div>
          </div>
        </div>

        <div class="flex justify-end gap-2" style="border-top:1px solid var(--border); padding-top:1.25rem;">
          <button class="btn btn-secondary" id="close-excel-modal-btn">Cancel</button>
          <button class="btn btn-primary d-none" id="save-excel-import-btn">Confirm Import</button>
        </div>
      </div>
    `;

    modal.classList.add('active');

    // Download Sample template click
    document.getElementById('download-schema-template-btn').onclick = async () => {
      try {
        await ExcelEngine.downloadTemplate(moduleKey);
        appController.showToast('Template download started.', 'success');
      } catch (err) {
        appController.showToast(`Download failed: ${err.message}`, 'danger');
      }
    };

    // Close buttons
    const closeBtn = document.getElementById('close-excel-modal-btn');
    closeBtn.onclick = () => modal.classList.remove('active');
    
    // Parse file upload
    const fileInput = document.getElementById('generic-excel-file-input');
    const reportPanel = document.getElementById('excel-validation-report-panel');
    const tbody = document.getElementById('validation-report-tbody');
    const summaryGrid = document.getElementById('validation-summary-grid');
    const saveBtn = document.getElementById('save-excel-import-btn');
    const strategySelect = document.getElementById('duplicate-strategy-select');

    let importData = null;

    fileInput.onchange = async (e) => {
      const file = e.target.files[0];
      if (!file) return;

      try {
        appController.showToast('Validating file...', 'info');
        const report = await ExcelEngine.validateFile(file, moduleKey);
        importData = report;

        // Render detected column mapping & parsed values preview
        const colPreviewEl = document.getElementById('excel-column-mapping-preview');
        if (colPreviewEl && Array.isArray(report.columnMatches)) {
          const previewRows = (report.parsedItems || []).slice(0, 5);
          colPreviewEl.innerHTML = `
            <div style="background: var(--background); border: 1px solid var(--border); border-radius: var(--radius-sm); padding: 0.75rem;">
              <div style="font-weight: 700; font-size: 0.82rem; color: var(--primary); margin-bottom: 0.45rem;">
                <i class="fas fa-columns"></i> Detected Column Mapping (Header Row ${report.headerRowIndex || 1})
              </div>
              <div class="flex flex-wrap gap-1" style="margin-bottom: ${previewRows.length > 0 ? '0.75rem' : '0'};">
                ${report.columnMatches.map(m => `
                  <span class="badge badge-info" style="font-size: 0.74rem;">${m.excelHeader} &rarr; ${m.mappedKey}</span>
                `).join('')}
              </div>
              ${previewRows.length > 0 ? `
                <div style="font-weight: 600; font-size: 0.78rem; color: var(--text-muted); margin-bottom: 0.35rem;">Sample Parsed Data (First ${previewRows.length} rows — Exact Excel Values):</div>
                <div class="table-container" style="max-height: 150px; overflow: auto;">
                  <table class="data-table" style="font-size: 0.75rem; margin-bottom: 0;">
                    <thead>
                      <tr>
                        ${report.columnMatches.map(m => `<th>${m.excelHeader}</th>`).join('')}
                      </tr>
                    </thead>
                    <tbody>
                      ${previewRows.map(pi => `
                        <tr>
                          ${report.columnMatches.map(m => `<td>${pi.record[m.mappedKey] !== undefined ? pi.record[m.mappedKey] : ''}</td>`).join('')}
                        </tr>
                      `).join('')}
                    </tbody>
                  </table>
                </div>
              ` : ''}
            </div>
          `;
        }

        // Render validation table rows
        tbody.innerHTML = report.logs.map(log => `
          <tr>
            <td class="font-semibold">${log.rowNo}</td>
            <td style="font-family: monospace;">${log.primaryId}</td>
            <td>
              <span class="badge ${log.status === 'Valid' ? 'badge-success' : log.status === 'Duplicate' ? 'badge-warning' : 'badge-danger'}">
                ${log.status}
              </span>
            </td>
            <td>${log.message}</td>
          </tr>
        `).join('');

        // Render summary
        const s = report.summary;
        summaryGrid.innerHTML = `
          <div>Total Rows: <strong>${s.total}</strong></div>
          <div style="color: var(--success);">New Valid: <strong>${s.imported}</strong></div>
          <div style="color: var(--warning);" id="summary-update-label">Updates: <strong>${s.updated}</strong></div>
          <div style="color: var(--danger);">Failed (Errors): <strong>${s.failed}</strong></div>
        `;

        // Update strategy change listener to dynamically modify stats representation
        strategySelect.onchange = () => {
          const strategy = strategySelect.value;
          const label = document.getElementById('summary-update-label');
          if (strategy === 'skip') {
            label.innerHTML = `Skipped: <strong>${s.updated}</strong>`;
            label.style.color = 'var(--text-muted)';
          } else {
            label.innerHTML = `Updates: <strong>${s.updated}</strong>`;
            label.style.color = 'var(--warning)';
          }
        };

        // Trigger strategy change init
        strategySelect.onchange();

        reportPanel.classList.remove('d-none');
        if (s.imported > 0 || s.updated > 0) {
          saveBtn.classList.remove('d-none');
        } else {
          saveBtn.classList.add('d-none');
        }
      } catch (err) {
        appController.showToast(err.message, 'danger');
        fileInput.value = '';
        reportPanel.classList.add('d-none');
        saveBtn.classList.add('d-none');
      }
    };

    // Save import data to DB
    saveBtn.onclick = async () => {
      if (!importData) return;
      
      saveBtn.disabled = true;
      saveBtn.innerHTML = '<i class="fas fa-spinner fa-spin"></i> Saving records...';

      try {
        const session = Auth.getCurrentSession();
        if (!session) throw new Error('No active user session found.');

        // Save the uploaded Excel file as the module's template in the settings store
        const file = fileInput.files[0];
        if (file) {
          try {
            const base64Data = await new Promise((resolve, reject) => {
              const reader = new FileReader();
              reader.onload = () => resolve(reader.result.split(',')[1]);
              reader.onerror = (err) => reject(err);
              reader.readAsDataURL(file);
            });
            await VaultDB.put('settings', { key: `excel_template_${moduleKey}`, value: base64Data });
          } catch (templateErr) {
            console.error("Failed to save template to settings store:", templateErr);
          }
        }

        const strategy = strategySelect.value; // 'overwrite' or 'skip'
        let importedCount = 0;
        let updatedCount = 0;
        let skippedCount = 0;

        for (const item of importData.parsedItems) {
          if (item.isDuplicate) {
            if (strategy === 'skip') {
              skippedCount++;
              continue;
            }
            
            // Overwrite strategy: merge folders/sublists to prevent loss
            const old = item.existingRecord;
            if (old) {
              if (moduleKey === 'phd_students') {
                item.record.progressReports = old.progressReports || [];
                item.record.examRecords = old.examRecords || [];
                item.record.documents = old.documents || [];
                item.record.vault = old.vault || {};
                item.record.vaultFiles = old.vaultFiles || [];
                item.record.committeeHistory = old.committeeHistory || [];
                item.record.modifications = old.modifications || [];
                item.record.phdMarks = old.phdMarks || [];
                item.record.guideAllocationLetter = old.guideAllocationLetter || '';
                item.record.racFormationLetter = old.racFormationLetter || '';
                item.record.racCommitteeOrder = old.racCommitteeOrder || '';
                item.record.progressReportNotice = old.progressReportNotice || '';
                item.record.synopsisNotice = old.synopsisNotice || '';
                item.record.synopsisSubmission = old.synopsisSubmission || '';
                item.record.synopsisApproval = old.synopsisApproval || '';
                item.record.preThesisNotice = old.preThesisNotice || '';
                item.record.preThesisSubmission = old.preThesisSubmission || '';
                item.record.preThesisApproval = old.preThesisApproval || '';
                item.record.finalThesisNotice = old.finalThesisNotice || '';
                item.record.thesisSubmission = old.thesisSubmission || '';
                item.record.thesisApproval = old.thesisApproval || '';
                item.record.noDuesFile = old.noDuesFile || '';
                item.record.noDuesCleared = old.noDuesCleared || false;
              } else if (moduleKey === 'faculty' || moduleKey === 'staff') {
                item.record.documents = old.documents || [];
                item.record.photo = old.photo || '';
                if (moduleKey === 'faculty') {
                  item.record.faculty_type = item.record.faculty_type || old.faculty_type || 'CSE';
                  if (!item.record.seniorityOrder && old.seniorityOrder) {
                    item.record.seniorityOrder = old.seniorityOrder;
                  }
                }
              }
            }
            updatedCount++;
          } else {
            importedCount++;
          }

          // Write to IndexedDB
          await VaultDB.put(config.storeName, item.record);
        }

        // Write Audit Logs
        const detailsLog = `Import summary: Imported ${importedCount} new, Updated ${updatedCount} profiles, Skipped ${skippedCount} duplicates.`;
        await VaultDB.addLog(session.username, session.name, `EXCEL_IMPORT_${moduleKey.toUpperCase()}`, detailsLog);

        appController.showToast(`Import completed successfully. ${importedCount} added, ${updatedCount} updated.`, 'success');
        modal.classList.remove('active');
        
        // Reload current view
        const currentView = appController.currentView;
        appController.navigateTo(currentView);

      } catch (err) {
        appController.showToast(`Transaction failed: ${err.message}`, 'danger');
        saveBtn.disabled = false;
        saveBtn.innerHTML = 'Confirm Import';
      }
    };
  }

  // Bind Events on Loaded Pages
  static bindPageEvents(viewName, appController) {
    const session = Auth.getCurrentSession();
    const modal = document.getElementById('app-modal');
    const closeIcon = document.getElementById('modal-close-icon');

    const openModal = (title, bodyHtml) => {
      UI.openModal(title, bodyHtml);
    };
    
    const closeModal = () => {
      UI.closeModal();
    };
    
    if (closeIcon) {
      closeIcon.onclick = closeModal;
    }
    if (modal) {
      modal.onclick = (e) => {
        if (e.target === modal) closeModal();
      };
    }

    const readFileAsBase64 = (file) => {
      return new Promise((resolve, reject) => {
        const reader = new FileReader();
        reader.onload = () => resolve(reader.result);
        reader.onerror = (e) => reject(e);
        reader.readAsDataURL(file);
      });
    };

    if (viewName === 'dashboard') {
      // Toggle Task Status
      document.querySelectorAll('.task-checkbox').forEach(cb => {
        cb.addEventListener('change', async () => {
          const id = parseInt(cb.getAttribute('data-id'));
          const tasksSetting = await VaultDB.get('settings', 'tasks');
          if (tasksSetting) {
            const list = tasksSetting.value;
            const task = list.find(t => t.id === id);
            if (task) {
              task.status = cb.checked ? 'completed' : 'pending';
              await VaultDB.put('settings', tasksSetting);
              
              await VaultDB.addLog(session.username, session.name, 'UPDATE_TASK', `Marked task "${task.text}" as ${task.status}`);
              appController.showToast(`Task marked as ${task.status}`, 'success');
              appController.navigateTo('dashboard');
            }
          }
        });
      });

      // Add Task Modal
      const addTaskBtn = document.getElementById('add-task-btn');
      if (addTaskBtn) {
        addTaskBtn.addEventListener('click', () => {
          const bodyHtml = `
            <form id="create-task-form">
              <div class="form-group">
                <label class="form-label">Task Description</label>
                <input type="text" id="new-task-desc" class="form-control" placeholder="e.g. Verify thesis folders" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Deadline</label>
                <input type="date" id="new-task-date" class="form-control" style="padding-left: 1rem;" required>
              </div>
              <div class="flex justify-end gap-2" style="margin-top: 1.5rem;">
                <button type="button" class="btn btn-secondary" id="cancel-create-task">Cancel</button>
                <button type="submit" class="btn btn-primary">Add Task</button>
              </div>
            </form>
          `;
          openModal('Add Action Item', bodyHtml);
          document.getElementById('cancel-create-task').addEventListener('click', closeModal);
          
          document.getElementById('create-task-form').addEventListener('submit', async (e) => {
            e.preventDefault();
            const text = document.getElementById('new-task-desc').value.trim();
            const date = document.getElementById('new-task-date').value;

            try {
              const tasksSetting = await VaultDB.get('settings', 'tasks') || { key: 'tasks', value: [] };
              const list = tasksSetting.value;
              const nextId = list.length > 0 ? Math.max(...list.map(t => t.id)) + 1 : 1;
              list.push({ id: nextId, text, deadline: date, status: 'pending' });
              
              await VaultDB.put('settings', tasksSetting);
              await VaultDB.addLog(session.username, session.name, 'CREATE_TASK', `Created action task: ${text}`);
              
              appController.showToast('Task added.', 'success');
              closeModal();
              appController.navigateTo('dashboard');
            } catch (err) {
              appController.showToast(err.message, 'danger');
            }
          });
        });
      }
    }

    if (viewName === 'ug_students' || viewName === 'pg_students') {
      const type = viewName === 'ug_students' ? 'UG' : 'PG';
      const moduleKey = viewName === 'ug_students' ? 'ug_students' : 'pg_students';

      const searchInput = document.getElementById('student-search-input');
      const filterBatch = document.getElementById('filter-batch');
      const filterProg = document.getElementById('filter-programme');
      const filterNoc = document.getElementById('filter-noc');

      const applyFilters = () => {
        const query = searchInput.value.toLowerCase().trim();
        const batch = filterBatch.value;
        const prog = filterProg.value;
        const noc = filterNoc.value;

        const rows = document.querySelectorAll('#student-table-body tr');
        let visibleCount = 0;

        rows.forEach(row => {
          if (row.cells.length <= 1) return;

          const text = row.innerText.toLowerCase();
          const rowProg = row.cells[type === 'UG' ? 3 : 2].innerText;
          const rowBatch = row.cells[type === 'UG' ? 5 : 4].innerText;
          const rowNoc = row.cells[type === 'UG' ? 6 : 5].innerText.toLowerCase();

          const matchesSearch = text.includes(query);
          const matchesBatch = !batch || rowBatch === batch;
          const matchesProg = !prog || rowProg === prog;
          const matchesNoc = !noc || (noc === 'yes' && rowNoc.includes('issued')) || (noc === 'no' && rowNoc.includes('not issued'));

          if (matchesSearch && matchesBatch && matchesProg && matchesNoc) {
            row.classList.remove('d-none');
            visibleCount++;
          } else {
            row.classList.add('d-none');
          }
        });

        const label = document.getElementById('table-count-label');
        if (label) {
          label.innerText = `Showing ${visibleCount} students`;
        }
      };

      if (searchInput) searchInput.addEventListener('input', applyFilters);
      if (filterBatch) filterBatch.addEventListener('change', applyFilters);
      if (filterProg) filterProg.addEventListener('change', applyFilters);
      if (filterNoc) filterNoc.addEventListener('change', applyFilters);

      // Reusable Excel Import Binding
      const importExcelBtn = document.getElementById('import-excel-btn');
      if (importExcelBtn) {
        importExcelBtn.onclick = () => {
          this.openExcelImportModal(moduleKey, appController);
        };
      }

      // Reusable Excel Export Binding (with active filter mapping)
      const exportExcelBtn = document.getElementById('export-excel-btn');
      if (exportExcelBtn) {
        exportExcelBtn.onclick = async () => {
          try {
            appController.showToast('Generating export...', 'info');
            const allStudents = await VaultDB.getAll('students');
            const typeStudents = allStudents.filter(s => s.type === type);

            // Filter manually based on current UI states
            const query = searchInput ? searchInput.value.toLowerCase().trim() : '';
            const batch = filterBatch ? filterBatch.value : '';
            const prog = filterProg ? filterProg.value : '';
            const noc = filterNoc ? filterNoc.value : '';

            const filteredData = typeStudents.filter(s => {
              const nameMatch = s.name.toLowerCase().includes(query) || s.regNo.toLowerCase().includes(query);
              const batchMatch = !batch || s.batch === batch;
              const progMatch = !prog || s.programme === prog;
              const nocMatch = !noc || (noc === 'yes' && s.nocIssued === 'yes') || (noc === 'no' && s.nocIssued !== 'yes');
              return nameMatch && batchMatch && progMatch && nocMatch;
            });

            await ExcelEngine.exportData(filteredData, moduleKey, `${type}_Students_Export`);
            
            // Log export
            await VaultDB.addLog(session.username, session.name, `EXCEL_EXPORT_${moduleKey.toUpperCase()}`, `Exported ${filteredData.length} filtered student records.`);
            appController.showToast('Export downloaded successfully.', 'success');
          } catch (err) {
            appController.showToast(err.message, 'danger');
          }
        };
      }

      // Add Student Modal Trigger
      const addStudentBtn = document.getElementById('add-student-btn');
      if (addStudentBtn) {
        addStudentBtn.addEventListener('click', () => {
          const bodyHtml = `
            <form id="create-student-form">
              <div class="form-group">
                <label class="form-label">Registration Number (Required)</label>
                <input type="text" id="new-s-reg" class="form-control" placeholder="e.g. ${type}2026005" style="padding-left: 1rem;" required autocomplete="off">
              </div>
              ${type === 'UG' ? `
                <div class="form-group">
                  <label class="form-label">Roll Number (Required)</label>
                  <input type="text" id="new-s-roll" class="form-control" placeholder="e.g. SU-UG-2605" style="padding-left: 1rem;" required autocomplete="off">
                </div>
              ` : ''}
              <div class="form-group">
                <label class="form-label">Student Name</label>
                <input type="text" id="new-s-name" class="form-control" placeholder="John Doe" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Programme</label>
                <input type="text" id="new-s-prog" class="form-control" placeholder="e.g. B.Tech AI & ML" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Semester</label>
                <input type="number" id="new-s-sem" class="form-control" value="1" min="1" max="10" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Batch</label>
                <input type="text" id="new-s-batch" class="form-control" placeholder="e.g. 2026-2030" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Mobile Number</label>
                <input type="text" id="new-s-mobile" class="form-control" placeholder="9876543210" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Email Address</label>
                <input type="email" id="new-s-email" class="form-control" placeholder="john.doe@shooliniuniversity.com" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Admission Date</label>
                <input type="date" id="new-s-adm" class="form-control" style="padding-left: 1rem;" required>
              </div>
              <div class="flex justify-end gap-2" style="margin-top: 1.5rem;">
                <button type="button" class="btn btn-secondary" id="cancel-create-student">Cancel</button>
                <button type="submit" class="btn btn-primary">Create Profile</button>
              </div>
            </form>
          `;
          openModal(`Add New ${type} Student`, bodyHtml);
          document.getElementById('cancel-create-student').addEventListener('click', closeModal);

          document.getElementById('create-student-form').addEventListener('submit', async (e) => {
            e.preventDefault();
            const regNo = document.getElementById('new-s-reg').value.trim();
            const name = document.getElementById('new-s-name').value.trim();
            const programme = document.getElementById('new-s-prog').value.trim();
            const semester = document.getElementById('new-s-sem').value;
            const batch = document.getElementById('new-s-batch').value.trim();
            const mobile = document.getElementById('new-s-mobile').value.trim();
            const email = document.getElementById('new-s-email').value.trim();
            const admissionDate = document.getElementById('new-s-adm').value;
            
            try {
              const existing = await VaultDB.get('students', regNo);
              if (existing) {
                appController.showToast('Registration Number already exists.', 'danger');
                return;
              }

              const newStudent = {
                regNo, name, type, programme, semester, batch, mobile, email, admissionDate,
                status: 'active', nocIssued: 'no'
              };

              if (type === 'UG') {
                newStudent.rollNo = document.getElementById('new-s-roll').value.trim();
              }

              await VaultDB.put('students', newStudent);
              await VaultDB.addLog(session.username, session.name, 'CREATE_STUDENT', `Created student profile: ${name} (${regNo})`);
              
              appController.showToast('Student profile created.', 'success');
              closeModal();
              appController.navigateTo(viewName);
            } catch (err) {
              appController.showToast(err.message, 'danger');
            }
          });
        });
      }

      // Edit Student Modal Trigger
      document.querySelectorAll('.edit-student-btn').forEach(btn => {
        btn.addEventListener('click', async () => {
          const regNo = btn.getAttribute('data-id');
          const s = await VaultDB.get('students', regNo);

          const bodyHtml = `
            <form id="edit-student-form">
              <div class="form-group">
                <label class="form-label">Registration Number (Read-only)</label>
                <input type="text" class="form-control" value="${s.regNo}" disabled style="padding-left: 1rem;">
              </div>
              ${type === 'UG' ? `
                <div class="form-group">
                  <label class="form-label">Roll Number</label>
                  <input type="text" id="edit-s-roll" class="form-control" value="${s.rollNo || ''}" style="padding-left: 1rem;" required>
                </div>
              ` : ''}
              <div class="form-group">
                <label class="form-label">Student Name</label>
                <input type="text" id="edit-s-name" class="form-control" value="${s.name}" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Programme</label>
                <input type="text" id="edit-s-prog" class="form-control" value="${s.programme}" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Semester</label>
                <input type="number" id="edit-s-sem" class="form-control" value="${s.semester}" min="1" max="10" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Batch</label>
                <input type="text" id="edit-s-batch" class="form-control" value="${s.batch}" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Mobile Number</label>
                <input type="text" id="edit-s-mobile" class="form-control" value="${s.mobile}" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Email Address</label>
                <input type="email" id="edit-s-email" class="form-control" value="${s.email}" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Status</label>
                <select id="edit-s-status" class="form-control" style="padding-left: 1rem;">
                  <option value="active" ${s.status === 'active' ? 'selected' : ''}>Active</option>
                  <option value="inactive" ${s.status === 'inactive' ? 'selected' : ''}>Inactive</option>
                  <option value="archived" ${s.status === 'archived' ? 'selected' : ''}>Archived</option>
                </select>
              </div>
              <div class="flex justify-end gap-2" style="margin-top: 1.5rem;">
                <button type="button" class="btn btn-secondary" id="cancel-edit-student">Cancel</button>
                <button type="submit" class="btn btn-primary">Save Changes</button>
              </div>
            </form>
          `;

          openModal(`Edit Student Profile: ${s.name}`, bodyHtml);
          document.getElementById('cancel-edit-student').addEventListener('click', closeModal);

          document.getElementById('edit-student-form').addEventListener('submit', async (e) => {
            e.preventDefault();
            const name = document.getElementById('edit-s-name').value.trim();
            const programme = document.getElementById('edit-s-prog').value.trim();
            const semester = document.getElementById('edit-s-sem').value;
            const batch = document.getElementById('edit-s-batch').value.trim();
            const mobile = document.getElementById('edit-s-mobile').value.trim();
            const email = document.getElementById('edit-s-email').value.trim();
            const status = document.getElementById('edit-s-status').value;

            try {
              const updated = { ...s, name, programme, semester, batch, mobile, email, status };
              if (type === 'UG') {
                updated.rollNo = document.getElementById('edit-s-roll').value.trim();
              }

              await VaultDB.put('students', updated);
              await VaultDB.addLog(session.username, session.name, 'EDIT_STUDENT', `Modified student profile: ${name} (${regNo})`);
              
              appController.showToast('Student profile updated.', 'success');
              closeModal();
              appController.navigateTo(viewName);
            } catch (err) {
              appController.showToast(err.message, 'danger');
            }
          });
        });
      });

      // Delete Student Profile Action
      document.querySelectorAll('.delete-student-btn').forEach(btn => {
        btn.addEventListener('click', async () => {
          const regNo = btn.getAttribute('data-id');
          const confirmDel = confirm(`Are you sure you want to delete student profile ${regNo}? All documents and records associated will be lost.`);
          if (!confirmDel) return;

          try {
            await VaultDB.delete('students', regNo);
            await VaultDB.addLog(session.username, session.name, 'DELETE_STUDENT', `Deleted student profile: ${regNo}`);
            
            appController.showToast('Student profile deleted.', 'success');
            appController.navigateTo(viewName);
          } catch (err) {
            appController.showToast(err.message, 'danger');
          }
        });
      });

      // NOC Management Modal
      document.querySelectorAll('.manage-noc-btn').forEach(btn => {
        btn.addEventListener('click', async () => {
          const regNo = btn.getAttribute('data-id');
          const s = await VaultDB.get('students', regNo);
          const canIssueNoc = Auth.hasPermission('students.edit');
          const canUploadNocFile = Auth.hasPermission('students.docs.upload');
          const editPermitted = canIssueNoc || canUploadNocFile;

          const nextNocNo = s.nocNumber || `NOC/${type}/${new Date().getFullYear()}/${Math.floor(100 + Math.random() * 900)}`;
          const today = s.nocIssueDate || new Date().toISOString().split('T')[0];

          const bodyHtml = `
            <div class="flex-column gap-3">
              <div class="panel" style="margin-bottom: 0; background-color: var(--background);">
                <h4 style="margin-bottom: 0.5rem;">Current NOC Status: 
                  <span class="badge ${s.nocIssued === 'yes' ? 'badge-success' : 'badge-secondary'}">
                    ${s.nocIssued === 'yes' ? 'ISSUED' : 'NOT ISSUED'}
                  </span>
                </h4>
                ${s.nocIssued === 'yes' ? `
                  <div style="font-size: 0.9rem; margin-top: 0.5rem; display: grid; grid-template-columns: 1fr 1fr; gap: 0.5rem;">
                    <div><strong>NOC Number:</strong> ${s.nocNumber}</div>
                    <div><strong>Date Issued:</strong> ${s.nocIssueDate}</div>
                    <div style="grid-column: span 2;"><strong>Purpose:</strong> ${s.nocPurpose}</div>
                  </div>
                  <div class="flex gap-2" style="margin-top: 1rem;">
                    ${(Auth.hasPermission('vault.print') || Auth.hasPermission('students.docs.download')) ? `
                      <button id="print-noc-doc" class="btn btn-primary btn-sm">
                        <i class="fas fa-print"></i> Print / Download NOC
                      </button>
                    ` : ''}
                    ${s.nocFile ? `
                      <div class="flex gap-1 align-center">
                        ${Auth.hasPermission('students.docs.view') ? `<button class="btn btn-secondary btn-sm" onclick="window.viewDocument('${s.nocFile.replace(/'/g, "\\'")}', 'Signed_NOC_${s.regNo}.pdf')" title="Show"><i class="fas fa-eye"></i> Show</button>` : ''}
                        ${Auth.hasPermission('vault.print') ? `<button class="btn btn-secondary btn-sm" onclick="window.printDocument('${s.nocFile.replace(/'/g, "\\'")}', 'Signed_NOC_${s.regNo}.pdf')" title="Print"><i class="fas fa-print"></i> Print</button>` : ''}
                        ${Auth.hasPermission('students.docs.download') ? `<button class="btn btn-secondary btn-sm" onclick="window.downloadDocument('${s.nocFile.replace(/'/g, "\\'")}', 'Signed_NOC_${s.regNo}.pdf')" title="Download"><i class="fas fa-download"></i> Download</button>` : ''}
                      </div>
                    ` : ''}
                  </div>
                ` : '<p class="text-muted" style="font-size: 0.85rem; margin-top: 0.25rem;">No certificate has been generated for this student yet.</p>'}
              </div>

              ${editPermitted ? `
                <form id="issue-noc-form">
                  <h4 style="margin-bottom: 1rem; border-bottom: 1px solid var(--border); padding-bottom: 0.5rem;">Issue / Update NOC</h4>
                  <div class="form-group">
                    <label class="form-label">Enable NOC Issue</label>
                    <select id="noc-issued-toggle" class="form-control" style="padding-left: 1rem;">
                      <option value="no" ${s.nocIssued === 'no' ? 'selected' : ''}>No (Revoke/Cancel NOC)</option>
                      <option value="yes" ${s.nocIssued === 'yes' ? 'selected' : ''}>Yes (Issue NOC)</option>
                    </select>
                  </div>
                  <div id="noc-details-fields" class="${s.nocIssued === 'yes' ? '' : 'd-none'}">
                    <div class="form-group">
                      <label class="form-label">NOC Serial Number</label>
                      <input type="text" id="noc-serial" class="form-control" value="${nextNocNo}" style="padding-left: 1rem;" required>
                    </div>
                    <div class="form-group">
                      <label class="form-label">Issue Date</label>
                      <input type="date" id="noc-date" class="form-control" value="${today}" style="padding-left: 1rem;" required>
                    </div>
                    <div class="form-group">
                      <label class="form-label">Purpose / Description</label>
                      <textarea id="noc-purpose" class="form-control" placeholder="e.g. Permission for Summer Internship at ISRO" style="padding-left: 1rem; min-height: 80px;" required>${s.nocPurpose || ''}</textarea>
                    </div>
                    ${canUploadNocFile ? `
                      <div class="form-group">
                        <label class="form-label">Upload Signed NOC copy (PDF/Image - optional)</label>
                        <input type="file" id="noc-signed-file" class="form-control" style="padding-left: 1rem;" accept="application/pdf,image/*">
                      </div>
                    ` : ''}
                  </div>

                  <div class="flex justify-end gap-2" style="margin-top: 1.5rem;">
                    <button type="button" class="btn btn-secondary" id="cancel-issue-noc">Close</button>
                    <button type="submit" class="btn btn-primary">Save NOC Details</button>
                  </div>
                </form>
              ` : `
                <div class="text-right" style="margin-top: 1rem;">
                  <button type="button" class="btn btn-secondary" id="cancel-issue-noc">Close</button>
                </div>
              `}
            </div>
          `;

          openModal(`NOC Certificate Manager: ${s.name}`, bodyHtml);
          document.getElementById('cancel-issue-noc').addEventListener('click', closeModal);

          const printBtn = document.getElementById('print-noc-doc');
          if (printBtn) {
            printBtn.onclick = () => {
              this.printNocDocument(s);
            };
          }

          const toggleSelect = document.getElementById('noc-issued-toggle');
          const detailsArea = document.getElementById('noc-details-fields');
          if (toggleSelect && detailsArea) {
            toggleSelect.onchange = () => {
              if (toggleSelect.value === 'yes') {
                detailsArea.classList.remove('d-none');
              } else {
                detailsArea.classList.add('d-none');
              }
            };
          }

          const issueForm = document.getElementById('issue-noc-form');
          if (issueForm) {
            issueForm.addEventListener('submit', async (e) => {
              e.preventDefault();
              const nocIssued = document.getElementById('noc-issued-toggle').value;
              
              try {
                const updatedS = { ...s, nocIssued };
                
                if (nocIssued === 'yes') {
                  updatedS.nocNumber = document.getElementById('noc-serial').value.trim();
                  updatedS.nocIssueDate = document.getElementById('noc-date').value;
                  updatedS.nocPurpose = document.getElementById('noc-purpose').value.trim();
                  
                  const fileInput = document.getElementById('noc-signed-file');
                  if (fileInput && fileInput.files.length > 0) {
                    const base64 = await readFileAsBase64(fileInput.files[0]);
                    updatedS.nocFile = base64;
                    await VaultDB.put('students', updatedS);
                    await VaultDB.addLog(session.username, session.name, 'ISSUE_NOC', `Issued signed NOC (${updatedS.nocNumber}) to ${s.name}`);
                    appController.showToast('NOC details issued with file successfully.', 'success');
                    closeModal();
                    appController.navigateTo(viewName);
                    return;
                  }
                } else {
                  updatedS.nocNumber = '';
                  updatedS.nocIssueDate = '';
                  updatedS.nocPurpose = '';
                  updatedS.nocFile = '';
                }

                await VaultDB.put('students', updatedS);
                await VaultDB.addLog(session.username, session.name, 'ISSUE_NOC', 
                  nocIssued === 'yes' ? `Issued NOC (${updatedS.nocNumber}) to ${s.name}` : `Revoked/Removed NOC for ${s.name}`
                );

                appController.showToast(nocIssued === 'yes' ? 'NOC certificate details updated.' : 'NOC status revoked.', 'success');
                closeModal();
                appController.navigateTo(viewName);
              } catch (err) {
                appController.showToast(err.message, 'danger');
              }
            });
          }
        });
      });
    }

     if (viewName === 'phd_students') {
      const container = document.getElementById('phd-view-container');
      const searchInput = document.getElementById('phd-search-input');
      const filterStatus = document.getElementById('filter-phd-status');
      const gridBtn = document.getElementById('view-mode-grid-btn');
      const tableBtn = document.getElementById('view-mode-table-btn');
      const countLabel = document.getElementById('phd-table-count-label');

      let currentMode = localStorage.getItem('vault_phd_view_mode') || 'table';
      let phdStudents = [];

      // Navigation to templates repo
      const templatesNavBtn = document.getElementById('phd-templates-nav-btn');
      if (templatesNavBtn) {
        templatesNavBtn.onclick = () => {
          appController.navigateTo('templates');
        };
      }

      // Edit PhD modal trigger
      const triggerEditPhd = async (regNo) => {
        const p = await VaultDB.get('students', regNo);
        if (!p) return;
        const facultyMembers = await VaultDB.getAll('faculty');
        const currentCourse = p.courseName || p.course || p.programme || '';
        const presetCourses = ['PhD CSE', 'PhD Data Science', 'PhD Mathematics', 'PhD Artificial Intelligence'];
        const customCourseOpt = (currentCourse && !presetCourses.includes(currentCourse))
          ? `<option value="${currentCourse}" selected>${currentCourse}</option>`
          : '';
        const currentSup = p.supervisor || '';
        const currentCoSup = p.coSupervisor || '';
        const parsedAdmYear = p.admissionYear || (p.admissionDate && !isNaN(new Date(p.admissionDate).getTime()) ? new Date(p.admissionDate).getFullYear() : '');

        const bodyHtml = `
          <form id="edit-phd-form">
            <div class="form-group">
              <label class="form-label">Registration Number (Read-only)</label>
              <input type="text" class="form-control" value="${p.regNo}" disabled style="padding-left: 1rem;">
            </div>
            <div class="form-group">
              <label class="form-label">Scholar Name</label>
              <input type="text" id="edit-phd-name" class="form-control" value="${p.name || ''}" style="padding-left: 1rem;" required>
            </div>
            <div class="form-group">
              <label class="form-label">Email Address</label>
              <input type="email" id="edit-phd-email" class="form-control" value="${p.email || ''}" style="padding-left: 1rem;">
            </div>
            <div class="form-group">
              <label class="form-label">Mobile Number</label>
              <input type="text" id="edit-phd-mobile" class="form-control" value="${p.mobile || ''}" style="padding-left: 1rem;">
            </div>
            <div class="form-group">
              <label class="form-label">Specialization</label>
              <input type="text" id="edit-phd-specialization" class="form-control" value="${p.specialization || p.researchArea || ''}" style="padding-left: 1rem;">
            </div>
            <div class="form-group">
              <label class="form-label">Course / Discipline</label>
              <select id="edit-phd-course" class="form-control" style="padding-left: 1rem;">
                <option value="" ${!currentCourse ? 'selected' : ''}>Select Course (Optional)</option>
                ${customCourseOpt}
                <option value="PhD CSE" ${currentCourse === 'PhD CSE' ? 'selected' : ''}>PhD CSE</option>
                <option value="PhD Data Science" ${currentCourse === 'PhD Data Science' ? 'selected' : ''}>PhD Data Science</option>
                <option value="PhD Mathematics" ${currentCourse === 'PhD Mathematics' ? 'selected' : ''}>PhD Mathematics</option>
                <option value="PhD Artificial Intelligence" ${currentCourse === 'PhD Artificial Intelligence' ? 'selected' : ''}>PhD Artificial Intelligence</option>
              </select>
            </div>
            <div class="form-group">
              <label class="form-label">Research Supervisor</label>
              <select id="edit-phd-super" class="form-control" style="padding-left: 1rem;">
                <option value="">Select Supervisor</option>
                ${(currentSup && !facultyMembers.some(f => f.name === currentSup)) ? `<option value="${currentSup}" selected>${currentSup}</option>` : ''}
                ${facultyMembers.map(f => `<option value="${f.name}" ${currentSup === f.name ? 'selected' : ''}>${f.name} (${f.faculty_type})</option>`).join('')}
              </select>
            </div>
            <div class="form-group">
              <label class="form-label">Co-Supervisor</label>
              <select id="edit-phd-cosuper" class="form-control" style="padding-left: 1rem;">
                <option value="">None</option>
                ${(currentCoSup && !facultyMembers.some(f => f.name === currentCoSup)) ? `<option value="${currentCoSup}" selected>${currentCoSup}</option>` : ''}
                ${facultyMembers.map(f => `<option value="${f.name}" ${currentCoSup === f.name ? 'selected' : ''}>${f.name} (${f.faculty_type})</option>`).join('')}
              </select>
            </div>
            <div class="form-group">
              <label class="form-label">Admission Year</label>
              <input type="number" id="edit-phd-admission-year" class="form-control" value="${parsedAdmYear}" style="padding-left: 1rem;">
            </div>
            <div class="form-group" id="edit-phd-exit-year-group" style="display: ${p.status && p.status !== 'active' ? 'block' : 'none'};">
              <label class="form-label">Graduation / Exit Year</label>
              <input type="number" id="edit-phd-exit-year" class="form-control" value="${p.exitYear || ''}" placeholder="e.g. 2026" style="padding-left: 1rem;">
            </div>
            <div class="form-group">
              <label class="form-label">Status</label>
              <select id="edit-phd-status" class="form-control" style="padding-left: 1rem;">
                <option value="active" ${p.status === 'active' || !p.status ? 'selected' : ''}>Active</option>
                <option value="passed_out" ${p.status === 'passed_out' ? 'selected' : ''}>Passed Out / Graduated</option>
                <option value="dropout" ${p.status === 'dropout' ? 'selected' : ''}>Dropped Out</option>
                <option value="withdrawn" ${p.status === 'withdrawn' ? 'selected' : ''}>Withdrawn</option>
                <option value="removed" ${p.status === 'removed' ? 'selected' : ''}>Removed</option>
                <option value="rusticated" ${p.status === 'rusticated' ? 'selected' : ''}>Rusticated / Terminated</option>
              </select>
            </div>
            <div class="flex justify-end gap-2" style="margin-top: 1.5rem;">
              <button type="button" class="btn btn-secondary" id="cancel-edit-phd">Cancel</button>
              <button type="submit" class="btn btn-primary">Save Changes</button>
            </div>
          </form>
        `;
        openModal('Edit PhD Scholar Profile', bodyHtml);
        document.getElementById('cancel-edit-phd').onclick = closeModal;

        // Dynamic Exit Year field display toggle based on status change in Edit modal
        const statusSelectEl = document.getElementById('edit-phd-status');
        const exitYearGroupEl = document.getElementById('edit-phd-exit-year-group');
        statusSelectEl.onchange = () => {
          if (statusSelectEl.value !== 'active') {
            exitYearGroupEl.style.display = 'block';
          } else {
            exitYearGroupEl.style.display = 'none';
            document.getElementById('edit-phd-exit-year').value = '';
          }
        };

        // Synchronize Supervisor select options based on course selection in edit modal
        const courseSelect = document.getElementById('edit-phd-course');
        const superSelect = document.getElementById('edit-phd-super');
        const cosuperSelect = document.getElementById('edit-phd-cosuper');
        const updateEditSupervisors = () => {
          const type = courseSelect.value.includes('Mathematics') ? 'Mathematics' : 'CSE';
          const filtered = courseSelect.value ? facultyMembers.filter(f => f.faculty_type === type) : facultyMembers;
          const prevSup = superSelect.value || currentSup;
          const prevCoSup = cosuperSelect.value || currentCoSup;
          superSelect.innerHTML = `<option value="">Select Supervisor</option>` +
            ((prevSup && !filtered.some(f => f.name === prevSup)) ? `<option value="${prevSup}" selected>${prevSup}</option>` : '') +
            filtered.map(f => `<option value="${f.name}" ${prevSup === f.name ? 'selected' : ''}>${f.name}</option>`).join('');
          cosuperSelect.innerHTML = `<option value="">None</option>` +
            ((prevCoSup && !filtered.some(f => f.name === prevCoSup)) ? `<option value="${prevCoSup}" selected>${prevCoSup}</option>` : '') +
            filtered.map(f => `<option value="${f.name}" ${prevCoSup === f.name ? 'selected' : ''}>${f.name}</option>`).join('');
        };
        courseSelect.onchange = updateEditSupervisors;

        document.getElementById('edit-phd-form').onsubmit = async (e) => {
          e.preventDefault();
          try {
            p.name = document.getElementById('edit-phd-name').value.trim();
            const em = document.getElementById('edit-phd-email').value.trim();
            if (em) p.email = em; else delete p.email;
            const mob = document.getElementById('edit-phd-mobile').value.trim();
            if (mob) p.mobile = mob; else delete p.mobile;
            const spec = document.getElementById('edit-phd-specialization').value.trim();
            if (spec) p.specialization = spec; else delete p.specialization;
            const crs = courseSelect.value.trim();
            if (crs) { p.courseName = crs; p.course = crs; } else { delete p.courseName; delete p.course; delete p.programme; }
            const sup = superSelect.value.trim();
            if (sup) p.supervisor = sup; else delete p.supervisor;
            const cosup = cosuperSelect.value.trim();
            if (cosup) p.coSupervisor = cosup; else delete p.coSupervisor;
            p.status = statusSelectEl.value;
            const admYrRaw = document.getElementById('edit-phd-admission-year').value.trim();
            if (admYrRaw) p.admissionYear = admYrRaw; else delete p.admissionYear;
            p.exitYear = document.getElementById('edit-phd-exit-year').value.trim() ? parseInt(document.getElementById('edit-phd-exit-year').value.trim(), 10) : null;
            if (p.enrollNo !== undefined) delete p.enrollNo;

            await VaultDB.put('students', p);
            await VaultDB.addLog(session.username, session.name, 'EDIT_PHD_SCHOLAR', `Modified PhD profile: ${p.name} (${regNo})`);
            appController.showToast('PhD scholar profile updated.', 'success');
            closeModal();
            appController.navigateTo('phd_students');
          } catch (err) {
            appController.showToast(err.message, 'danger');
          }
        };
      };

      // Soft Delete / Archive PhD scholar trigger
      const triggerSoftDeletePhd = async (regNo) => {
        const p = await VaultDB.get('students', regNo);
        if (!p) {
          appController.showToast('PhD scholar not found.', 'danger');
          return;
        }

        const reason = prompt(`Enter the reason for archiving PhD scholar ${p.name || regNo}:`);
        if (reason === null) return; // User cancelled
        const cleanReason = reason.trim() || 'Archived by Administrator';

        try {
          p.status = 'removed'; // Change status to removed
          p.archiveDate = new Date().toLocaleDateString('en-GB'); // DD/MM/YYYY
          p.archiveReason = cleanReason;
          p.archivedBy = session.username;

          await VaultDB.put('students', p);
          await VaultDB.addLog(session.username, session.name, 'ARCHIVE_PHD_SCHOLAR', `Archived PhD Profile: ${regNo} - Reason: ${cleanReason}`);
          appController.showToast('PhD scholar profile archived.', 'success');
          appController.navigateTo('phd_students');
        } catch (err) {
          appController.showToast(err.message, 'danger');
        }
      };

      // Restore PhD scholar trigger (Super Admin only)
      const triggerRestorePhd = async (regNo) => {
        if (!session || session.role !== 'super_admin') {
          appController.showToast('Unauthorized: Only Super Admin can restore scholars.', 'danger');
          return;
        }

        const p = await VaultDB.get('students', regNo);
        if (!p) {
          appController.showToast('PhD scholar not found.', 'danger');
          return;
        }

        if (confirm(`Are you sure you want to restore PhD scholar ${p.name || regNo} to the Active Students list?`)) {
          try {
            p.status = 'active'; // Change status back to active
            delete p.archiveDate;
            delete p.archiveReason;
            delete p.archivedBy;

            await VaultDB.put('students', p);
            await VaultDB.addLog(session.username, session.name, 'RESTORE_PHD_SCHOLAR', `Restored PhD Profile: ${regNo}`);
            appController.showToast('PhD scholar profile restored to Active list.', 'success');
            appController.navigateTo('phd_students');
          } catch (err) {
            appController.showToast(err.message, 'danger');
          }
        }
      };

      // Permanent Delete PhD scholar trigger
      const triggerPermanentDeletePhd = async (regNo) => {
        const p = await VaultDB.get('students', regNo);
        if (!p) {
          appController.showToast('PhD scholar not found.', 'danger');
          return;
        }

        if (confirm(`WARNING: Are you sure you want to PERMANENTLY delete PhD scholar ${p.name || regNo}? All associated records, progress reports, and documents will be permanently lost from the database. This action CANNOT be undone.`)) {
          try {
            await VaultDB.delete('students', regNo);
            await VaultDB.addLog(session.username, session.name, 'PERMANENT_DELETE_PHD_SCHOLAR', `Permanently deleted PhD Profile: ${regNo}`);
            appController.showToast('PhD scholar profile permanently deleted.', 'success');
            appController.navigateTo('phd_students');
          } catch (err) {
            appController.showToast(err.message, 'danger');
          }
        }
      };

      // Core Render Function
      const renderPhdList = (filtered) => {
        if (!container) return;
        const activeTab = appController.activePhdListTab || 'active';

        if (countLabel) {
          countLabel.innerText = `Showing ${filtered.length} scholars`;
        }

        if (currentMode === 'list') {
          gridBtn.classList.remove('btn-secondary');
          gridBtn.classList.add('btn-primary');
          tableBtn.classList.remove('btn-primary');
          tableBtn.classList.add('btn-secondary');

          if (filtered.length === 0) {
            container.innerHTML = `<div class="panel text-center text-muted" style="width: 100%;">No PhD scholar records found.</div>`;
          } else {
            container.innerHTML = `
              <div class="dashboard-grid" style="grid-template-columns: repeat(auto-fill, minmax(320px, 1fr)); gap: 1.5rem; width: 100%;">
                ${filtered.map(p => {
                  const specVal = p.specialization || p.researchArea || '';
                  const courseVal = p.courseName || p.programme || '';
                  const supVal = p.supervisor || '';
                  const coSupVal = p.coSupervisor || '';
                  const hasMetaBox = Boolean(specVal || courseVal || supVal || coSupVal || activeTab === 'past');
                  return `
                  <div class="widget-card animate-fade-in flex flex-column justify-between" style="border-top: 4px solid var(--primary); padding: 1.5rem; background-color: var(--surface); border-radius: var(--radius-md); box-shadow: var(--shadow-sm); height: 100%;">
                    <div>
                      <div class="flex justify-between align-start" style="margin-bottom: 1rem; width: 100%;">
                        <div>
                          <h4 class="font-bold" style="font-size: 1.15rem; margin: 0; color: var(--text);">${p.name}</h4>
                          ${p.regNo ? `<div class="text-muted" style="font-family: monospace; font-size: 0.8rem; margin-top: 0.25rem;">Reg No: ${p.regNo}</div>` : ''}
                          ${p.mobile ? `<div class="text-muted" style="font-size: 0.8rem; margin-top: 0.1rem;">Contact: ${p.mobile}</div>` : ''}
                        </div>
                        <span class="badge ${
                          p.status === 'active' || !p.status ? 'badge-success' : 
                          p.status === 'passed_out' ? 'badge-primary' : 
                          p.status === 'dropout' ? 'badge-warning' : 
                          p.status === 'withdrawn' ? 'badge-info' : 
                          p.status === 'removed' ? 'badge-secondary' : 
                          p.status === 'rusticated' ? 'badge-danger' : 'badge-secondary'
                        }">
                          ${!p.status || p.status === 'active' ? 'ACTIVE' :
                            p.status === 'passed_out' ? 'PASSED OUT / GRADUATED' :
                            p.status === 'dropout' ? 'DROPPED OUT' :
                            p.status === 'withdrawn' ? 'WITHDRAWN' :
                            p.status === 'removed' ? 'REMOVED' :
                            p.status === 'rusticated' ? 'RUSTICATED / TERMINATED' : p.status.toUpperCase()}
                        </span>
                      </div>

                      ${hasMetaBox ? `
                        <div style="font-size: 0.85rem; background-color: var(--background); padding: 0.75rem; border-radius: var(--radius-sm); border: 1px solid var(--border); margin-bottom: 1.25rem;">
                          ${specVal ? `
                            <div style="margin-bottom: 0.4rem; text-overflow: ellipsis; overflow: hidden;">
                              <span class="text-muted"><i class="fas fa-atom" style="width: 16px;"></i> Specialization:</span> 
                              <strong>${specVal}</strong>
                            </div>
                          ` : ''}
                          ${courseVal ? `
                            <div style="margin-bottom: 0.4rem; text-overflow: ellipsis; overflow: hidden;">
                              <span class="text-muted"><i class="fas fa-graduation-cap" style="width: 16px;"></i> Course:</span> 
                              <strong>${courseVal}</strong>
                            </div>
                          ` : ''}
                          ${Auth.hasPermission('phd.supervisor.view') && supVal ? `
                            <div style="margin-bottom: 0.4rem;">
                              <span class="text-muted"><i class="fas fa-user-tie" style="width: 16px;"></i> Research Supervisor:</span> 
                              <strong>${supVal}</strong>
                            </div>
                          ` : ''}
                          ${Auth.hasPermission('phd.supervisor.view') && coSupVal ? `
                            <div>
                              <span class="text-muted"><i class="fas fa-users" style="width: 16px;"></i> Co-Supervisor:</span> 
                              <strong>${coSupVal}</strong>
                            </div>
                          ` : ''}
                          ${activeTab === 'past' ? `
                            <div style="font-size: 0.8rem; border-top: 1px dashed var(--border); margin-top: 0.5rem; padding-top: 0.5rem;">
                              <div style="color: var(--danger);"><i class="fas fa-history" style="width: 16px;"></i> Archived: <strong>${p.archiveDate || ''}</strong></div>
                              <div class="text-muted" style="margin-top: 0.2rem;">By: <strong>${p.archivedBy || ''}</strong></div>
                              <div class="text-muted" style="margin-top: 0.2rem; font-style: italic; white-space: normal; word-break: break-word;">Reason: "${p.archiveReason || ''}"</div>
                            </div>
                          ` : ''}
                        </div>
                      ` : ''}
                    </div>

                    <div class="flex gap-1 justify-end" style="border-top: 1px solid var(--border); padding-top: 1rem; margin-top: auto; width: 100%;">
                      ${Auth.hasPermission('phd.profile') ? `
                        <button class="btn btn-primary btn-sm view-phd-profile-btn" data-id="${p.regNo}" style="flex: 1; justify-content: center;">
                          <i class="fas fa-folder-open"></i> Profile
                        </button>
                      ` : ''}
                      ${Auth.hasPermission('phd.edit') || Auth.hasPermission('phd.delete') ? `
                        ${activeTab === 'active' ? `
                          ${Auth.hasPermission('phd.edit') ? `
                            <button class="btn btn-secondary btn-sm edit-phd-btn" data-id="${p.regNo}" title="Edit Profile">
                              <i class="fas fa-edit"></i>
                            </button>
                          ` : ''}
                          ${Auth.hasPermission('phd.delete') ? `
                            <button class="btn btn-danger btn-sm archive-phd-btn" data-id="${p.regNo}" title="Archive Scholar">
                              <i class="fas fa-archive"></i>
                            </button>
                          ` : ''}
                        ` : `
                          ${session && session.role === 'super_admin' ? `
                            <button class="btn btn-success btn-sm restore-phd-btn" data-id="${p.regNo}" title="Restore Scholar">
                              <i class="fas fa-undo"></i>
                            </button>
                          ` : ''}
                          ${Auth.hasPermission('phd.delete') ? `
                            <button class="btn btn-danger btn-sm permanent-delete-phd-btn" data-id="${p.regNo}" title="Permanently Delete">
                              <i class="fas fa-trash-alt"></i>
                            </button>
                          ` : ''}
                        `}
                      ` : ''}
                    </div>
                  </div>
                `; }).join('')}
              </div>
            `;
          }
        } else {
          // Table Mode
          gridBtn.classList.remove('btn-primary');
          gridBtn.classList.add('btn-secondary');
          tableBtn.classList.remove('btn-secondary');
          tableBtn.classList.add('btn-primary');

          if (filtered.length === 0) {
            container.innerHTML = `<div class="panel text-center text-muted" style="width: 100%;">No PhD scholar records found.</div>`;
          } else {
            container.innerHTML = `
              <div class="table-container" style="width: 100%;">
                <table class="data-table">
                  <thead>
                    <tr>
                      <th>Registration No.</th>
                      <th>Scholar Name</th>
                      <th>Specialization</th>
                      ${activeTab === 'past' ? `
                        <th>Archive Details</th>
                      ` : (Auth.hasPermission('phd.supervisor.view') ? `
                        <th>Research Supervisor</th>
                        <th>Co-Supervisor</th>
                      ` : '')}
                      <th>Status</th>
                      <th>Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    ${filtered.map(p => `
                      <tr>
                        <td>
                          <div class="font-semibold" style="font-family: monospace;">${p.regNo || ''}</div>
                        </td>
                        <td>
                          <div class="font-semibold">${p.name || ''}</div>
                        </td>
                        <td style="white-space: normal; max-width: 150px;">${p.specialization || p.researchArea || ''}</td>
                        ${activeTab === 'past' ? `
                          <td style="font-size: 0.85rem; max-width: 250px; white-space: normal;">
                            ${p.archiveDate ? `<div><i class="fas fa-calendar-alt text-muted"></i> Date: <strong>${p.archiveDate}</strong></div>` : ''}
                            ${p.archivedBy ? `<div style="margin-top: 0.15rem;"><i class="fas fa-user-shield text-muted"></i> By: <strong>${p.archivedBy}</strong></div>` : ''}
                            ${p.archiveReason ? `<div class="text-muted" style="margin-top: 0.15rem; font-style: italic;">Reason: "${p.archiveReason}"</div>` : ''}
                          </td>
                        ` : (Auth.hasPermission('phd.supervisor.view') ? `
                          <td>${p.supervisor || ''}</td>
                          <td>${p.coSupervisor || ''}</td>
                        ` : '')}
                        <td>
                          <span class="badge ${
                            p.status === 'active' || !p.status ? 'badge-success' : 
                            p.status === 'passed_out' ? 'badge-primary' : 
                            p.status === 'dropout' ? 'badge-warning' : 
                            p.status === 'withdrawn' ? 'badge-info' : 
                            p.status === 'removed' ? 'badge-secondary' : 
                            p.status === 'rusticated' ? 'badge-danger' : 'badge-secondary'
                          }">
                            ${!p.status || p.status === 'active' ? 'ACTIVE' :
                              p.status === 'passed_out' ? 'PASSED OUT / GRADUATED' :
                              p.status === 'dropout' ? 'DROPPED OUT' :
                              p.status === 'withdrawn' ? 'WITHDRAWN' :
                              p.status === 'removed' ? 'REMOVED' :
                              p.status === 'rusticated' ? 'RUSTICATED / TERMINATED' : p.status.toUpperCase()}
                          </span>
                        </td>
                        <td>
                          <div class="flex gap-1">
                            ${Auth.hasPermission('phd.profile') ? `
                              <button class="btn btn-primary btn-sm view-phd-profile-btn" data-id="${p.regNo}">
                                <i class="fas fa-folder-open"></i> Profile
                              </button>
                            ` : ''}
                            ${Auth.hasPermission('phd.edit') || Auth.hasPermission('phd.delete') ? `
                              ${activeTab === 'active' ? `
                                ${Auth.hasPermission('phd.edit') ? `
                                  <button class="btn btn-secondary btn-sm edit-phd-btn" data-id="${p.regNo}">
                                    <i class="fas fa-edit"></i>
                                  </button>
                                ` : ''}
                                ${Auth.hasPermission('phd.delete') ? `
                                  <button class="btn btn-danger btn-sm archive-phd-btn" data-id="${p.regNo}">
                                    <i class="fas fa-archive"></i>
                                  </button>
                                ` : ''}
                              ` : `
                                ${session && session.role === 'super_admin' ? `
                                  <button class="btn btn-success btn-sm restore-phd-btn" data-id="${p.regNo}">
                                    <i class="fas fa-undo"></i>
                                  </button>
                                ` : ''}
                                ${Auth.hasPermission('phd.delete') ? `
                                  <button class="btn btn-danger btn-sm permanent-delete-phd-btn" data-id="${p.regNo}">
                                    <i class="fas fa-trash-alt"></i>
                                  </button>
                                ` : ''}
                              `}
                            ` : ''}
                          </div>
                        </td>
                      </tr>
                    `).join('')}
                  </tbody>
                </table>
              </div>
            `;
          }
        }

        // Re-bind actions dynamically
        container.querySelectorAll('.view-phd-profile-btn').forEach(btn => {
          btn.onclick = () => {
            const regNo = btn.getAttribute('data-id');
            appController.selectedPhdRegNo = regNo;
            appController.activePhdTab = 'profile';
            appController.navigateTo('phd_profile_detail');
          };
        });

        container.querySelectorAll('.edit-phd-btn').forEach(btn => {
          btn.onclick = () => {
            const regNo = btn.getAttribute('data-id');
            triggerEditPhd(regNo);
          };
        });

        container.querySelectorAll('.archive-phd-btn').forEach(btn => {
          btn.onclick = () => {
            const regNo = btn.getAttribute('data-id');
            triggerSoftDeletePhd(regNo);
          };
        });

        container.querySelectorAll('.restore-phd-btn').forEach(btn => {
          btn.onclick = () => {
            const regNo = btn.getAttribute('data-id');
            triggerRestorePhd(regNo);
          };
        });

        container.querySelectorAll('.permanent-delete-phd-btn').forEach(btn => {
          btn.onclick = () => {
            const regNo = btn.getAttribute('data-id');
            triggerPermanentDeletePhd(regNo);
          };
        });
      };

      const tabActive = document.getElementById('phd-tab-active');
      const tabPast = document.getElementById('phd-tab-past');
      const filterAdmissionYear = document.getElementById('filter-phd-admission-year');
      const filterExitYear = document.getElementById('filter-phd-exit-year');

      const updateTabsUi = () => {
        const activeTab = appController.activePhdListTab || 'active';
        if (activeTab === 'active') {
          if (tabActive) {
            tabActive.classList.add('active');
            tabActive.style.borderBottom = '2px solid var(--primary)';
            tabActive.style.color = 'var(--primary)';
          }
          if (tabPast) {
            tabPast.classList.remove('active');
            tabPast.style.borderBottom = '2px solid transparent';
            tabPast.style.color = 'var(--text-muted)';
          }
          
          if (filterStatus) filterStatus.style.display = 'none';
          if (filterAdmissionYear) filterAdmissionYear.style.display = 'none';
          if (filterExitYear) filterExitYear.style.display = 'none';
        } else {
          if (tabPast) {
            tabPast.classList.add('active');
            tabPast.style.borderBottom = '2px solid var(--primary)';
            tabPast.style.color = 'var(--primary)';
          }
          if (tabActive) {
            tabActive.classList.remove('active');
            tabActive.style.borderBottom = '2px solid transparent';
            tabActive.style.color = 'var(--text-muted)';
          }
          
          if (filterStatus) filterStatus.style.display = 'block';
          if (filterAdmissionYear) filterAdmissionYear.style.display = 'block';
          if (filterExitYear) filterExitYear.style.display = 'block';
        }
      };

      if (tabActive) {
        tabActive.onclick = () => {
          appController.activePhdListTab = 'active';
          updateTabsUi();
          applyPhdFilters();
        };
      }
      if (tabPast) {
        tabPast.onclick = () => {
          appController.activePhdListTab = 'past';
          updateTabsUi();
          applyPhdFilters();
        };
      }

      // Populate unique admission/exit years dynamically in dropdown options
      const populateYearFilters = () => {
        if (!filterAdmissionYear || !filterExitYear) return;
        
        const admissionYears = [...new Set(phdStudents.map(p => p.admissionYear).filter(Boolean))].sort((a, b) => b - a);
        filterAdmissionYear.innerHTML = `<option value="">Admission Year</option>` + admissionYears.map(y => `<option value="${y}">${y}</option>`).join('');
        
        const exitYears = [...new Set(phdStudents.map(p => p.exitYear).filter(Boolean))].sort((a, b) => b - a);
        filterExitYear.innerHTML = `<option value="">Exit/Grad Year</option>` + exitYears.map(y => `<option value="${y}">${y}</option>`).join('');
      };

      // Filter function
      const getFilteredPhdScholars = () => {
        const query = searchInput ? searchInput.value.toLowerCase().trim() : '';
        const status = filterStatus ? filterStatus.value : '';
        const admissionYear = filterAdmissionYear ? filterAdmissionYear.value : '';
        const exitYear = filterExitYear ? filterExitYear.value : '';
        const activeTab = appController.activePhdListTab || 'active';

        return phdStudents.filter(p => {
          // Tab check: Present Students ('active' or unset) vs Past / Pass-Out Students
          const isScholarActive = !p.status || p.status === 'active';
          if (activeTab === 'active' && !isScholarActive) return false;
          if (activeTab === 'past' && isScholarActive) return false;

          // Text search matching
          const matchText = (p.name && p.name.toLowerCase().includes(query)) || 
                            (p.regNo && p.regNo.toLowerCase().includes(query)) || 
                            (p.supervisor && p.supervisor.toLowerCase().includes(query)) || 
                            (p.specialization && p.specialization.toLowerCase().includes(query)) ||
                            (p.courseName && p.courseName.toLowerCase().includes(query)) ||
                            (p.researchArea && p.researchArea.toLowerCase().includes(query));

          // In Past tab, apply advanced filters
          if (activeTab === 'past') {
            const matchStatus = !status || p.status === status || (status === 'passed_out' && (p.status === 'completed' || p.status === 'passed_out'));
            const matchAdmission = !admissionYear || String(p.admissionYear) === admissionYear;
            const matchExit = !exitYear || String(p.exitYear) === exitYear;
            return matchText && matchStatus && matchAdmission && matchExit;
          }

          return matchText;
        });
      };

      const applyPhdFilters = () => {
        renderPhdList(getFilteredPhdScholars());
      };

      // Fetch and Initialize PhD Scholar list
      (async () => {
        try {
          const allStudents = await VaultDB.getAll('students');
          phdStudents = allStudents.filter(s => s.type === 'PhD');
          // Sort by seniority Registration Number ascending
          phdStudents.sort((a, b) => {
            return (a.regNo || '').localeCompare(b.regNo || '', undefined, { numeric: true, sensitivity: 'base' });
          });

          populateYearFilters();
          updateTabsUi();
          applyPhdFilters();
        } catch (err) {
          appController.showToast(err.message, 'danger');
        }
      })();

      // Search & filter event listeners
      if (searchInput) searchInput.addEventListener('input', applyPhdFilters);
      if (filterStatus) filterStatus.addEventListener('change', applyPhdFilters);
      if (filterAdmissionYear) filterAdmissionYear.addEventListener('change', applyPhdFilters);
      if (filterExitYear) filterExitYear.addEventListener('change', applyPhdFilters);

      // View Mode click handlers
      if (gridBtn) {
        gridBtn.onclick = () => {
          currentMode = 'list';
          localStorage.setItem('vault_phd_view_mode', 'list');
          applyPhdFilters();
        };
      }
      if (tableBtn) {
        tableBtn.onclick = () => {
          currentMode = 'table';
          localStorage.setItem('vault_phd_view_mode', 'table');
          applyPhdFilters();
        };
      }

      // Bind Excel Import Modal
      const importExcelBtn = document.getElementById('import-excel-btn');
      if (importExcelBtn) {
        importExcelBtn.onclick = () => {
          this.openExcelImportModal('phd_students', appController);
        };
      }

      // Bind Smart Document Ingest button for PhD module
      const smartUploadBtn = document.getElementById('phd-smart-upload-btn');
      if (smartUploadBtn) {
        smartUploadBtn.onclick = () => {
          const bodyHtml = `
            <div class="flex-column gap-3 animate-fade-in" style="font-size: 0.95rem;">
              <p class="text-muted" style="margin-bottom: 0.5rem;">
                Upload any official PhD document (Allocation Letter, Synopsis Order, Progress Report, Plagiarism Certificate, Marks Sheet, Discontinuation Notice, etc.).
                The system will automatically parse the file, match the candidate, classify the document, and update their profile details.
              </p>

              <div id="smart-ingest-dropzone" style="border: 2px dashed var(--primary); border-radius: var(--radius-md); padding: 2.5rem 1.5rem; text-align: center; background: rgba(46, 211, 183, 0.03); cursor: pointer; transition: all 0.2s ease;">
                <i class="fas fa-file-arrow-up" style="font-size: 3rem; color: var(--primary); margin-bottom: 0.75rem;"></i>
                <div style="font-weight: 700; font-size: 1.1rem; color: var(--text);">Drag & Drop PhD Document Here</div>
                <div class="text-muted" style="font-size: 0.85rem; margin-top: 0.25rem;">Supports PDF documents and clear scanned image files (PNG, JPG)</div>
                <button type="button" class="btn btn-primary btn-sm" style="margin-top: 1.25rem;" onclick="document.getElementById('smart-ingest-file-input').click()">
                  <i class="fas fa-folder-open"></i> Browse File
                </button>
                <input type="file" id="smart-ingest-file-input" class="d-none" accept="application/pdf,image/*">
              </div>

              <div id="smart-ingest-file-details" class="d-none" style="padding: 1rem; background: var(--surface); border: 1px solid var(--border); border-radius: var(--radius-sm);">
                <div class="flex justify-between align-center">
                  <div class="flex align-center gap-2">
                    <i class="fas fa-file-pdf" style="color: var(--danger); font-size: 1.5rem;"></i>
                    <div>
                      <div id="smart-ingest-filename" style="font-weight: 700; font-size: 0.95rem;">filename.pdf</div>
                      <div id="smart-ingest-filesize" class="text-muted" style="font-size: 0.8rem;">0 KB</div>
                    </div>
                  </div>
                  <button type="button" class="btn btn-danger btn-sm" id="smart-ingest-remove-file">
                    <i class="fas fa-times"></i>
                  </button>
                </div>
              </div>

              <div class="flex justify-end gap-2" style="margin-top: 1rem; border-top: 1px solid var(--border); padding-top: 1rem;">
                <button type="button" class="btn btn-secondary" id="cancel-smart-ingest-btn">Cancel</button>
                <button type="button" class="btn btn-primary" id="process-smart-ingest-btn" disabled>
                  <i class="fas fa-wand-magic-sparkles"></i> Scan & Classify
                </button>
              </div>
            </div>
          `;

          UI.openModal('Smart Document Upload & Auto-Classification', bodyHtml);

          let selectedFile = null;
          const dropzone = document.getElementById('smart-ingest-dropzone');
          const fileInput = document.getElementById('smart-ingest-file-input');
          const detailsEl = document.getElementById('smart-ingest-file-details');
          const filenameEl = document.getElementById('smart-ingest-filename');
          const filesizeEl = document.getElementById('smart-ingest-filesize');
          const processBtn = document.getElementById('process-smart-ingest-btn');
          const removeBtn = document.getElementById('smart-ingest-remove-file');

          const handleSelectedFile = (file) => {
            if (!file) return;
            selectedFile = file;
            filenameEl.innerText = file.name;
            filesizeEl.innerText = `${(file.size / 1024).toFixed(1)} KB`;
            detailsEl.classList.remove('d-none');
            dropzone.classList.add('d-none');
            processBtn.disabled = false;
          };

          dropzone.ondragover = (e) => { e.preventDefault(); dropzone.style.background = 'rgba(46, 211, 183, 0.1)'; };
          dropzone.ondragleave = (e) => { e.preventDefault(); dropzone.style.background = 'rgba(46, 211, 183, 0.03)'; };
          dropzone.ondrop = (e) => {
            e.preventDefault();
            dropzone.style.background = 'rgba(46, 211, 183, 0.03)';
            if (e.dataTransfer.files && e.dataTransfer.files[0]) {
              handleSelectedFile(e.dataTransfer.files[0]);
            }
          };

          fileInput.onchange = (e) => {
            if (e.target.files && e.target.files[0]) {
              handleSelectedFile(e.target.files[0]);
            }
          };

          removeBtn.onclick = () => {
            selectedFile = null;
            fileInput.value = '';
            detailsEl.classList.add('d-none');
            dropzone.classList.remove('d-none');
            processBtn.disabled = true;
          };

          document.getElementById('cancel-smart-ingest-btn').onclick = () => UI.closeModal();

          processBtn.onclick = async () => {
            if (!selectedFile) return;
            try {
              processBtn.disabled = true;
              processBtn.innerHTML = `<i class="fas fa-spinner fa-spin"></i> Reading Document...`;
              const base64 = await readFileAsBase64(selectedFile);
              await window.triggerSmartPhdDocumentIngest(base64, selectedFile.name, null, appController);
            } catch (err) {
              appController.showToast(`Upload failed: ${err.message}`, 'danger');
              processBtn.disabled = false;
              processBtn.innerHTML = `<i class="fas fa-wand-magic-sparkles"></i> Scan & Classify`;
            }
          };
        };
      }

      // Bind Bulk Document Upload button for PhD module
      const bulkUploadBtn = document.getElementById('phd-bulk-upload-btn');
      if (bulkUploadBtn) {
        bulkUploadBtn.onclick = () => {
          window.openBulkPhdDocumentIngestModal(null, appController);
        };
      }

      // Bind Excel Export (filtered records)
      const exportExcelBtn = document.getElementById('export-excel-btn');
      if (exportExcelBtn) {
        exportExcelBtn.onclick = async () => {
          try {
            appController.showToast('Generating export...', 'info');
            const filteredData = getFilteredPhdScholars();

            await ExcelEngine.exportData(filteredData, 'phd_students', 'PhD_Scholars_Export');
            
            await VaultDB.addLog(session.username, session.name, 'EXCEL_EXPORT_PHD', `Exported ${filteredData.length} filtered PhD scholar records.`);
            appController.showToast('Export downloaded successfully.', 'success');
          } catch (err) {
            appController.showToast(err.message, 'danger');
          }
        };
      }

      // Add PhD Scholar Modal
      const addPhdBtn = document.getElementById('add-phd-btn');
      if (addPhdBtn) {
        addPhdBtn.onclick = async () => {
          const facultyMembers = await VaultDB.getAll('faculty');
          const bodyHtml = `
            <form id="create-phd-form">
              <div class="form-group">
                <label class="form-label">Registration Number</label>
                <input type="text" id="phd-reg" class="form-control" placeholder="e.g. PHD2026001" style="padding-left: 1rem;" required autocomplete="off">
              </div>
              <div class="form-group">
                <label class="form-label">Scholar Name</label>
                <input type="text" id="phd-name" class="form-control" placeholder="Jane Smith" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Email Address (Optional)</label>
                <input type="email" id="phd-email" class="form-control" placeholder="Optional" style="padding-left: 1rem;">
              </div>
              <div class="form-group">
                <label class="form-label">Mobile Number</label>
                <input type="text" id="phd-mobile" class="form-control" placeholder="e.g. 9876543210" style="padding-left: 1rem;">
              </div>
              <div class="form-group">
                <label class="form-label">Specialization</label>
                <input type="text" id="phd-specialization" class="form-control" placeholder="e.g. PhD Data Science" style="padding-left: 1rem;">
              </div>
              <div class="form-group">
                <label class="form-label">Course / Discipline</label>
                <select id="phd-course" class="form-control" style="padding-left: 1rem;" required>
                  <option value="PhD CSE">PhD CSE</option>
                  <option value="PhD Data Science">PhD Data Science</option>
                  <option value="PhD Mathematics">PhD Mathematics</option>
                  <option value="PhD Artificial Intelligence">PhD Artificial Intelligence</option>
                </select>
              </div>
              <div class="form-group">
                <label class="form-label">Supervisor</label>
                <select id="phd-super" class="form-control" style="padding-left: 1rem;" required>
                  <option value="">Select Supervisor</option>
                  ${facultyMembers.filter(f => f.faculty_type === 'CSE').map(f => `<option value="${f.name}">${f.name}</option>`).join('')}
                </select>
              </div>
              <div class="form-group">
                <label class="form-label">Co-Supervisor</label>
                <select id="phd-cosuper" class="form-control" style="padding-left: 1rem;">
                  <option value="">None</option>
                  ${facultyMembers.filter(f => f.faculty_type === 'CSE').map(f => `<option value="${f.name}">${f.name}</option>`).join('')}
                </select>
              </div>
              <div class="form-group">
                <label class="form-label">Admission Year</label>
                <input type="number" id="phd-admission-year" class="form-control" value="${new Date().getFullYear()}" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group" id="phd-exit-year-group" style="display: none;">
                <label class="form-label">Graduation / Exit Year</label>
                <input type="number" id="phd-exit-year" class="form-control" placeholder="e.g. 2026" style="padding-left: 1rem;">
              </div>
              <div class="form-group">
                <label class="form-label">Status</label>
                <select id="phd-status" class="form-control" style="padding-left: 1rem;">
                  <option value="active">Active</option>
                  <option value="passed_out">Passed Out / Graduated</option>
                  <option value="dropout">Dropped Out</option>
                  <option value="withdrawn">Withdrawn</option>
                  <option value="removed">Removed</option>
                  <option value="rusticated">Rusticated / Terminated</option>
                </select>
              </div>
              <div class="flex justify-end gap-2" style="margin-top: 1.5rem;">
                <button type="button" class="btn btn-secondary" id="cancel-create-phd">Cancel</button>
                <button type="submit" class="btn btn-primary">Create Scholar</button>
              </div>
            </form>
          `;
          openModal('Add New PhD Scholar', bodyHtml);
          document.getElementById('cancel-create-phd').onclick = closeModal;

          // Dynamic Exit Year field display toggle based on status change in Add modal
          const statusSelectEl = document.getElementById('phd-status');
          const exitYearGroupEl = document.getElementById('phd-exit-year-group');
          statusSelectEl.onchange = () => {
            if (statusSelectEl.value !== 'active') {
              exitYearGroupEl.style.display = 'block';
            } else {
              exitYearGroupEl.style.display = 'none';
              document.getElementById('phd-exit-year').value = '';
            }
          };

          // Dynamically filter supervisor list in add modal based on course choice
          const courseSelect = document.getElementById('phd-course');
          const superSelect = document.getElementById('phd-super');
          const cosuperSelect = document.getElementById('phd-cosuper');
          courseSelect.onchange = () => {
            const type = courseSelect.value.includes('Mathematics') ? 'Mathematics' : 'CSE';
            const filtered = facultyMembers.filter(f => f.faculty_type === type);
            superSelect.innerHTML = `<option value="">Select Supervisor</option>` + filtered.map(f => `<option value="${f.name}">${f.name}</option>`).join('');
            cosuperSelect.innerHTML = `<option value="">None</option>` + filtered.map(f => `<option value="${f.name}">${f.name}</option>`).join('');
          };

          document.getElementById('create-phd-form').onsubmit = async (e) => {
            e.preventDefault();
            const regNo = document.getElementById('phd-reg').value.trim();
            const name = document.getElementById('phd-name').value.trim();
            const email = document.getElementById('phd-email').value.trim();
            const mobile = document.getElementById('phd-mobile').value.trim();
            const specialization = document.getElementById('phd-specialization').value.trim();
            const course = courseSelect.value;
            const supervisor = superSelect.value;
            const coSupervisor = cosuperSelect.value;
            const status = statusSelectEl.value;
            const admissionYear = parseInt(document.getElementById('phd-admission-year').value.trim(), 10) || new Date().getFullYear();
            const exitYear = document.getElementById('phd-exit-year').value.trim() ? parseInt(document.getElementById('phd-exit-year').value.trim(), 10) : null;

            try {
              const existing = await VaultDB.get('students', regNo);
              if (existing) {
                appController.showToast('Registration Number already exists.', 'danger');
                return;
              }

              const newScholar = {
                regNo,
                name,
                ...(email ? { email } : {}),
                ...(mobile ? { mobile } : {}),
                ...(specialization ? { specialization } : {}),
                ...(course ? { courseName: course, course } : {}),
                ...(supervisor ? { supervisor } : {}),
                ...(coSupervisor ? { coSupervisor } : {}),
                admissionYear,
                exitYear,
                type: 'PhD',
                status,
                admissionDate: new Date().toISOString().split('T')[0],
                examRecords: [],
                progressReports: [],
                phdMarks: [],
                documents: [],
                vault: {}
              };

              await VaultDB.put('students', newScholar);
              await VaultDB.addLog(session.username, session.name, 'CREATE_PHD_SCHOLAR', `Registered new PhD scholar: ${name} (${regNo})`);
              appController.showToast('Scholar added successfully.', 'success');
              closeModal();
              appController.navigateTo('phd_students');
            } catch (err) {
              appController.showToast(err.message, 'danger');
            }
          };
        };
      }
    }

    if (viewName === 'phd_profile_detail') {
      const regNo = appController.selectedPhdRegNo;

      document.querySelectorAll('.phd-tab-nav').forEach(btn => {
        btn.onclick = () => {
          const tab = btn.getAttribute('data-tab');
          appController.activePhdTab = tab;
          appController.navigateTo('phd_profile_detail');
        };
      });

      const backBtn = document.getElementById('back-to-phd-list');
      if (backBtn) {
        backBtn.onclick = () => {
          appController.navigateTo('phd_students');
        };
      }

      // Bind Auto-Ingest Document in Scholar Profile File Header
      const profileSmartUploadBtn = document.getElementById('profile-smart-upload-btn');
      if (profileSmartUploadBtn) {
        profileSmartUploadBtn.onclick = () => {
          if (!Auth.hasPermission('phd.docs.upload')) {
            appController.showToast('Access Denied: You do not have permission to upload PhD documents.', 'danger');
            return;
          }
          const bodyHtml = `
            <div class="flex-column gap-3 animate-fade-in" style="font-size: 0.95rem;">
              <p class="text-muted" style="margin-bottom: 0.5rem;">
                Upload an official PhD document for this candidate. The system will automatically scan the content, classify the slot in their Vault, and sync any newly detected profile fields.
              </p>

              <div id="profile-ingest-dropzone" style="border: 2px dashed var(--primary); border-radius: var(--radius-md); padding: 2.5rem 1.5rem; text-align: center; background: rgba(46, 211, 183, 0.03); cursor: pointer; transition: all 0.2s ease;">
                <i class="fas fa-file-arrow-up" style="font-size: 3rem; color: var(--primary); margin-bottom: 0.75rem;"></i>
                <div style="font-weight: 700; font-size: 1.1rem; color: var(--text);">Drop Document Here to Ingest</div>
                <div class="text-muted" style="font-size: 0.85rem; margin-top: 0.25rem;">Supports PDF documents and scanned images</div>
                <button type="button" class="btn btn-primary btn-sm" style="margin-top: 1.25rem;" onclick="document.getElementById('profile-ingest-file-input').click()">
                  <i class="fas fa-folder-open"></i> Browse File
                </button>
                <input type="file" id="profile-ingest-file-input" class="d-none" accept="application/pdf,image/*">
              </div>

              <div id="profile-ingest-file-details" class="d-none" style="padding: 1rem; background: var(--surface); border: 1px solid var(--border); border-radius: var(--radius-sm);">
                <div class="flex justify-between align-center">
                  <div class="flex align-center gap-2">
                    <i class="fas fa-file-pdf" style="color: var(--danger); font-size: 1.5rem;"></i>
                    <div>
                      <div id="profile-ingest-filename" style="font-weight: 700; font-size: 0.95rem;">filename.pdf</div>
                      <div id="profile-ingest-filesize" class="text-muted" style="font-size: 0.8rem;">0 KB</div>
                    </div>
                  </div>
                  <button type="button" class="btn btn-danger btn-sm" id="profile-ingest-remove-file">
                    <i class="fas fa-times"></i>
                  </button>
                </div>
              </div>

              <div class="flex justify-end gap-2" style="margin-top: 1rem; border-top: 1px solid var(--border); padding-top: 1rem;">
                <button type="button" class="btn btn-secondary" id="cancel-profile-ingest-btn">Cancel</button>
                <button type="button" class="btn btn-primary" id="process-profile-ingest-btn" disabled>
                  <i class="fas fa-wand-magic-sparkles"></i> Scan & Ingest
                </button>
              </div>
            </div>
          `;

          UI.openModal('Ingest Document for Scholar Dossier', bodyHtml);

          let selectedFile = null;
          const dropzone = document.getElementById('profile-ingest-dropzone');
          const fileInput = document.getElementById('profile-ingest-file-input');
          const detailsEl = document.getElementById('profile-ingest-file-details');
          const filenameEl = document.getElementById('profile-ingest-filename');
          const filesizeEl = document.getElementById('profile-ingest-filesize');
          const processBtn = document.getElementById('process-profile-ingest-btn');
          const removeBtn = document.getElementById('profile-ingest-remove-file');

          const handleSelectedFile = (file) => {
            if (!file) return;
            selectedFile = file;
            filenameEl.innerText = file.name;
            filesizeEl.innerText = `${(file.size / 1024).toFixed(1)} KB`;
            detailsEl.classList.remove('d-none');
            dropzone.classList.add('d-none');
            processBtn.disabled = false;
          };

          dropzone.ondragover = (e) => { e.preventDefault(); dropzone.style.background = 'rgba(46, 211, 183, 0.1)'; };
          dropzone.ondragleave = (e) => { e.preventDefault(); dropzone.style.background = 'rgba(46, 211, 183, 0.03)'; };
          dropzone.ondrop = (e) => {
            e.preventDefault();
            dropzone.style.background = 'rgba(46, 211, 183, 0.03)';
            if (e.dataTransfer.files && e.dataTransfer.files[0]) {
              handleSelectedFile(e.dataTransfer.files[0]);
            }
          };

          fileInput.onchange = (e) => {
            if (e.target.files && e.target.files[0]) {
              handleSelectedFile(e.target.files[0]);
            }
          };

          removeBtn.onclick = () => {
            selectedFile = null;
            fileInput.value = '';
            detailsEl.classList.add('d-none');
            dropzone.classList.remove('d-none');
            processBtn.disabled = true;
          };

          document.getElementById('cancel-profile-ingest-btn').onclick = () => UI.closeModal();

          processBtn.onclick = async () => {
            if (!selectedFile) return;
            try {
              processBtn.disabled = true;
              processBtn.innerHTML = `<i class="fas fa-spinner fa-spin"></i> Reading Document...`;
              const base64 = await readFileAsBase64(selectedFile);
              await window.triggerSmartPhdDocumentIngest(base64, selectedFile.name, regNo, appController);
            } catch (err) {
              appController.showToast(`Upload failed: ${err.message}`, 'danger');
              processBtn.disabled = false;
              processBtn.innerHTML = `<i class="fas fa-wand-magic-sparkles"></i> Scan & Ingest`;
            }
          };
        };
      }

      // Bind Bulk PhD Document Upload in Scholar Profile Header
      const profileBulkUploadBtn = document.getElementById('profile-bulk-upload-btn');
      if (profileBulkUploadBtn) {
        profileBulkUploadBtn.onclick = () => {
          if (!Auth.hasPermission('phd.docs.upload')) {
            appController.showToast('Access Denied: You do not have permission to upload PhD documents.', 'danger');
            return;
          }
          window.openBulkPhdDocumentIngestModal(regNo, appController);
        };
      }

      const bindFileUpload = (inputId, docFieldName, logActionCode, successMsg) => {
        const input = document.getElementById(inputId);
        if (input) {
          input.onchange = async (e) => {
            const file = e.target.files[0];
            if (!file) return;

            try {
              appController.showToast('Reading file...', 'info');
              const base64 = await readFileAsBase64(file);
              const p = await VaultDB.get('students', regNo);
              if (p) {
                const slotKey = docFieldName === 'guideAllocationLetter' ? 'racCommitteeOrder' : docFieldName;
                await VaultDB.commitDocumentIngestion(regNo, {
                  fileName: file.name,
                  fileBase64: base64,
                  slotKey: slotKey
                }, {}, session);
                
                await VaultDB.addLog(session.username, session.name, logActionCode, `Uploaded document ${file.name} for candidate ${p.name}`);
                appController.showToast(successMsg, 'success');
                appController.navigateTo('phd_profile_detail');
                
                // Trigger AI content scan and profile update
                await window.triggerDocumentAutoExtraction(base64, file.name, regNo, appController);
              }
            } catch (err) {
              appController.showToast(err.message, 'danger');
            }
          };
        }
      };

      bindFileUpload('phd-upload-guide-letter', 'guideAllocationLetter', 'UPLOAD_GUIDE_LETTER', 'Guide Allocation Letter uploaded.');
      // Committee Order Document: save file then silently auto-extract RGC members and update profile
      const orderLetterInput = document.getElementById('phd-upload-order-letter');
      if (orderLetterInput) {
        orderLetterInput.onchange = async (e) => {
          const file = e.target.files[0];
          if (!file) return;
          try {
            appController.showToast('Reading Committee Order Document...', 'info');
            const base64 = await readFileAsBase64(file);
            const p = await VaultDB.get('students', regNo);
            if (!p) return;

            // Save the document file cleanly into vault & profile
            await VaultDB.commitDocumentIngestion(regNo, {
              fileName: file.name,
              fileBase64: base64,
              slotKey: 'racCommitteeOrder'
            }, {}, session);
            await VaultDB.addLog(session.username, session.name, 'UPLOAD_RGC_ORDER', `Uploaded Committee Order Document ${file.name} for candidate ${p.name}`);
            appController.showToast('Committee Order Document uploaded. Extracting RGC member details...', 'info');
            appController.navigateTo('phd_profile_detail');

            // Extract text from document
            const text = await extractTextFromFile(base64);
            if (!text || text.trim().length < 10) {
              appController.showToast('Could not read text from document. Please check the file.', 'warning');
              return;
            }

            // Try Gemini AI first, fall back to regex
            let extractedData = {};
            const apiKey = localStorage.getItem('gemini_api_key');
            if (apiKey) {
              try {
                extractedData = await callGeminiAI(text, apiKey);
              } catch (err) {
                extractedData = parseTextWithRegex(text);
              }
            } else {
              extractedData = parseTextWithRegex(text);
            }

            // Fields to auto-apply from committee order (silently, no modal)
            const committeFields = ['racSupervisor', 'coSupervisor', 'racMember1', 'racMember2', 'racMember3', 'racMember4', 'racMember5', 'racExternal', 'racChairman', 'guideAllocationDate', 'orderNumber', 'rgcRevisionNote', 'researchTopic'];
            const freshStudent = await VaultDB.get('students', regNo);
            if (!freshStudent) return;

            let updatedCount = 0;
            committeFields.forEach(key => {
              const val = extractedData[key] !== undefined ? String(extractedData[key]).trim() : '';
              if (val) {
                freshStudent[key] = val;
                if (key === 'racSupervisor' && !freshStudent.supervisor) freshStudent.supervisor = val;
                if (key === 'researchTopic' && !freshStudent.thesisTitle) freshStudent.thesisTitle = val;
                updatedCount++;
              }
            });

            if (extractedData.racMembers && extractedData.racMembers.length > 0) {
              freshStudent.racMembers = extractedData.racMembers;
            }
            if (extractedData.specialization && !freshStudent.specialization) {
              freshStudent.specialization = extractedData.specialization;
              updatedCount++;
            }
            if (extractedData.department && !freshStudent.department) {
              freshStudent.department = extractedData.department;
              updatedCount++;
            }
            // CRITICAL: Clean up any mistakenly assumed external expert if none was extracted
            if (!extractedData.racExternal && freshStudent.racExternal && (freshStudent.racExternal === 'Dr. Ravi Kant' || freshStudent.racExternal === 'Dr. Bharti Thakur')) {
              delete freshStudent.racExternal;
            }




            if (updatedCount > 0) {
              await VaultDB.put('students', freshStudent);
              await VaultDB.addLog(session.username, session.name, 'AI_AUTO_EXTRACT_PROFILE', `Auto-extracted ${updatedCount} RGC committee fields for ${freshStudent.name} from ${file.name}`);
              appController.showToast(`RGC details auto-populated (${updatedCount} fields updated).`, 'success');
              appController.navigateTo('phd_profile_detail');
            } else {
              appController.showToast('Document uploaded. No RGC member names could be extracted automatically.', 'warning');
            }
          } catch (err) {
            appController.showToast('Upload failed: ' + err.message, 'danger');
          }
        };
      }

      // Edit RGC Committee Members Modal Trigger
      const editRgcBtn = document.getElementById('edit-rgc-members-btn');
      if (editRgcBtn) {
        editRgcBtn.onclick = async () => {
          const scholar = await VaultDB.get('students', regNo);
          if (!scholar) return;

          const bodyHtml = `
            <form id="edit-rgc-members-form" class="flex-column gap-3" style="font-size: 0.9rem;">
              <p class="text-muted" style="margin-bottom: 0.25rem;">
                Specify or update the official faculty nominees and their respective positions in the candidate's Research Guiding Committee (RGC).
              </p>

              <div class="form-group" style="margin-bottom: 0.5rem;">
                <label class="form-label" style="font-weight: 700;">Supervisor (Convener) <span class="text-danger">*</span></label>
                <input type="text" id="rgc-edit-supervisor" class="form-control" value="${scholar.racSupervisor || scholar.supervisor || ''}" placeholder="e.g. Prof. (Dr.) Pankaj Vaidya" style="padding-left: 0.85rem;" required>
              </div>

              <div class="form-group" style="margin-bottom: 0.5rem;">
                <label class="form-label" style="font-weight: 700;">Co-Supervisor (Optional)</label>
                <input type="text" id="rgc-edit-cosup" class="form-control" value="${scholar.coSupervisor || ''}" placeholder="e.g. Dr. Co-Supervisor Name" style="padding-left: 0.85rem;">
              </div>

              <div class="form-group" style="margin-bottom: 0.5rem;">
                <label class="form-label" style="font-weight: 700;">Committee Chairperson (Optional)</label>
                <input type="text" id="rgc-edit-chair" class="form-control" value="${scholar.racChairman || ''}" placeholder="e.g. Prof. Chairperson Name" style="padding-left: 0.85rem;">
              </div>

              <div class="form-group" style="margin-bottom: 0.5rem;">
                <label class="form-label" style="font-weight: 700;">RGC Member 1 <span class="text-danger">*</span></label>
                <input type="text" id="rgc-edit-mem1" class="form-control" value="${scholar.racMember1 || ''}" placeholder="e.g. Dr. Neeraj Gandotra" style="padding-left: 0.85rem;" required>
              </div>

              <div class="form-group" style="margin-bottom: 0.5rem;">
                <label class="form-label" style="font-weight: 700;">RGC Member 2 <span class="text-danger">*</span></label>
                <input type="text" id="rgc-edit-mem2" class="form-control" value="${scholar.racMember2 || ''}" placeholder="e.g. Dr. Hemant Sharma" style="padding-left: 0.85rem;" required>
              </div>

              <div class="form-group" style="margin-bottom: 0.5rem;">
                <label class="form-label" style="font-weight: 700;">RGC Member 3 (Optional)</label>
                <input type="text" id="rgc-edit-mem3" class="form-control" value="${scholar.racMember3 || ''}" placeholder="e.g. Dr. Member 3 Name" style="padding-left: 0.85rem;">
              </div>

              <div class="form-group" style="margin-bottom: 0.5rem;">
                <label class="form-label" style="font-weight: 700;">RGC Member 4 (Optional)</label>
                <input type="text" id="rgc-edit-mem4" class="form-control" value="${scholar.racMember4 || ''}" placeholder="e.g. Dr. Member 4 Name" style="padding-left: 0.85rem;">
              </div>

              <div class="form-group" style="margin-bottom: 0.5rem;">
                <label class="form-label" style="font-weight: 700;">RGC Member 5 (Optional)</label>
                <input type="text" id="rgc-edit-mem5" class="form-control" value="${scholar.racMember5 || ''}" placeholder="e.g. Dr. Member 5 Name" style="padding-left: 0.85rem;">
              </div>

              <div class="form-group" style="margin-bottom: 0.5rem;">
                <label class="form-label" style="font-weight: 700;">External Expert / Member (Optional)</label>
                <input type="text" id="rgc-edit-external" class="form-control" value="${scholar.racExternal || ''}" placeholder="e.g. Prof. Anil Joshi (Only if explicitly designated as External)" style="padding-left: 0.85rem;">
              </div>

              <div class="flex justify-end gap-2" style="margin-top: 1rem; border-top: 1px solid var(--border); padding-top: 1rem;">
                <button type="button" class="btn btn-secondary" id="cancel-edit-rgc-btn">Cancel</button>
                <button type="submit" class="btn btn-primary"><i class="fas fa-save"></i> Save Committee Details</button>
              </div>
            </form>
          `;

          UI.openModal('Edit Research Guiding Committee (RGC) Members', bodyHtml);
          document.getElementById('cancel-edit-rgc-btn').onclick = UI.closeModal;

          document.getElementById('edit-rgc-members-form').onsubmit = async (e) => {
            e.preventDefault();
            try {
              scholar.racSupervisor = document.getElementById('rgc-edit-supervisor').value.trim();
              if (scholar.racSupervisor) scholar.supervisor = scholar.racSupervisor;
              scholar.coSupervisor = document.getElementById('rgc-edit-cosup').value.trim();
              scholar.racChairman = document.getElementById('rgc-edit-chair').value.trim();
              scholar.racMember1 = document.getElementById('rgc-edit-mem1').value.trim();
              scholar.racMember2 = document.getElementById('rgc-edit-mem2').value.trim();
              scholar.racMember3 = document.getElementById('rgc-edit-mem3').value.trim();
              scholar.racMember4 = document.getElementById('rgc-edit-mem4').value.trim();
              scholar.racMember5 = document.getElementById('rgc-edit-mem5').value.trim();
              scholar.racExternal = document.getElementById('rgc-edit-external').value.trim();

              await VaultDB.put('students', scholar);
              const session = Auth.getCurrentSession();
              await VaultDB.addLog(session.username, session.name, 'UPDATE_RGC_MEMBERS', `Manually updated RGC committee members for ${scholar.name} (${scholar.regNo})`);
              appController.showToast('RGC Committee Members updated successfully.', 'success');
              UI.closeModal();
              appController.navigateTo('phd_profile_detail');
            } catch (err) {
              appController.showToast(err.message, 'danger');
            }
          };
        };
      }

      // --- Pass-Out Management Button Wires ---
      const gradBtn = document.getElementById('graduate-passout-btn');
      if (gradBtn) {
        gradBtn.onclick = async () => {
          if (confirm(`Move scholar ${regNo} to the Pass-Out List?\n\nAll complete records, documents, and progress reports will be safely retained and accessible in the Pass-Out List. No student record is deleted.`)) {
            await VaultDB.setStudentPassOutStatus(regNo, true, { note: 'Graduation confirmed. Scholar moved to Pass-Out List. Complete profile permanently retained.' }, session.name);
            appController.showToast('Scholar successfully moved to Pass-Out List.', 'success');
            appController.navigateTo('phd_profile_detail');
          }
        };
      }

      const revertBtn = document.getElementById('revert-passout-btn');
      if (revertBtn) {
        revertBtn.onclick = async () => {
          if (confirm(`Revert scholar ${regNo} back to Present Students list?`)) {
            await VaultDB.setStudentPassOutStatus(regNo, false, {}, session.name);
            appController.showToast('Scholar reverted to Present Students list.', 'success');
            appController.navigateTo('phd_profile_detail');
          }
        };
      }

      // --- Edit Scholar Basic Information Modal ---
      const editInfoBtn = document.getElementById('edit-scholar-info-btn');
      if (editInfoBtn) {
        editInfoBtn.onclick = async () => {
          const scholar = await VaultDB.get('students', regNo);
          if (!scholar) return;

          const bodyHtml = `
            <form id="edit-scholar-info-form" class="flex-column gap-3" style="font-size: 0.9rem;">
              <p class="text-muted" style="margin-bottom: 0.25rem;">
                Update official registration details, academic designation, course name, and supervisor allocation.
              </p>

              <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 0.75rem;">
                <div class="form-group" style="margin-bottom: 0;">
                  <label class="form-label" style="font-weight: 700;">Student Name <span class="text-danger">*</span></label>
                  <input type="text" id="info-edit-name" class="form-control" value="${scholar.name || ''}" required style="padding-left: 0.85rem;">
                </div>
                <div class="form-group" style="margin-bottom: 0;">
                  <label class="form-label" style="font-weight: 700;">Registration Number</label>
                  <input type="text" class="form-control" value="${scholar.regNo}" disabled style="padding-left: 0.85rem; font-family: monospace; background: var(--background);">
                </div>
              </div>

              <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 0.75rem;">
                <div class="form-group" style="margin-bottom: 0;">
                  <label class="form-label" style="font-weight: 700;">Designation</label>
                  <select id="info-edit-desig" class="form-control" style="padding-left: 0.85rem;">
                    <option value="" ${!scholar.designation ? 'selected' : ''}>Not Set</option>
                    <option value="Research Scholar" ${scholar.designation === 'Research Scholar' ? 'selected' : ''}>Research Scholar</option>
                    <option value="Junior Research Fellow (JRF)" ${scholar.designation === 'Junior Research Fellow (JRF)' ? 'selected' : ''}>Junior Research Fellow (JRF)</option>
                    <option value="Senior Research Fellow (SRF)" ${scholar.designation === 'Senior Research Fellow (SRF)' ? 'selected' : ''}>Senior Research Fellow (SRF)</option>
                    <option value="Project Fellow" ${scholar.designation === 'Project Fellow' ? 'selected' : ''}>Project Fellow</option>
                    <option value="PhD Graduate / Alumnus" ${scholar.designation === 'PhD Graduate / Alumnus' ? 'selected' : ''}>PhD Graduate / Alumnus</option>
                  </select>
                </div>
                <div class="form-group" style="margin-bottom: 0;">
                  <label class="form-label" style="font-weight: 700;">Course Name</label>
                  <input type="text" id="info-edit-course" class="form-control" value="${scholar.courseName || scholar.programme || ''}" style="padding-left: 0.85rem;">
                </div>
              </div>

              <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 0.75rem;">
                <div class="form-group" style="margin-bottom: 0;">
                  <label class="form-label" style="font-weight: 700;">Year of Admission</label>
                  <input type="text" id="info-edit-year" class="form-control" value="${scholar.admissionYear || (scholar.admissionDate ? scholar.admissionDate.substring(0, 4) : '')}" style="padding-left: 0.85rem;">
                </div>
                <div class="form-group" style="margin-bottom: 0;">
                  <label class="form-label" style="font-weight: 700;">Admission Date</label>
                  <input type="date" id="info-edit-admdate" class="form-control" value="${scholar.admissionDate || ''}" style="padding-left: 0.85rem;">
                </div>
              </div>

              <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 0.75rem;">
                <div class="form-group" style="margin-bottom: 0;">
                  <label class="form-label" style="font-weight: 700;">Supervisor Name</label>
                  <input type="text" id="info-edit-sup" class="form-control" value="${scholar.supervisor || scholar.racSupervisor || ''}" style="padding-left: 0.85rem;">
                </div>
                <div class="form-group" style="margin-bottom: 0;">
                  <label class="form-label" style="font-weight: 700;">Co-Supervisor Name</label>
                  <input type="text" id="info-edit-cosup" class="form-control" value="${scholar.coSupervisor || ''}" style="padding-left: 0.85rem;">
                </div>
              </div>

              <div class="form-group" style="margin-bottom: 0;">
                <label class="form-label" style="font-weight: 700;">Research Topic / Proposed Title</label>
                <input type="text" id="info-edit-topic" class="form-control" value="${scholar.researchTopic || scholar.thesisTitle || ''}" placeholder="e.g. Deep Learning Architectures for Signal Processing" style="padding-left: 0.85rem;">
              </div>

              <div class="flex justify-end gap-2" style="margin-top: 1rem; border-top: 1px solid var(--border); padding-top: 1rem;">
                <button type="button" class="btn btn-secondary" id="cancel-edit-info-btn">Cancel</button>
                <button type="submit" class="btn btn-primary"><i class="fas fa-save"></i> Save Changes</button>
              </div>
            </form>
          `;

          UI.openModal('Edit Student Information', bodyHtml);
          document.getElementById('cancel-edit-info-btn').onclick = UI.closeModal;

          document.getElementById('edit-scholar-info-form').onsubmit = async (e) => {
            e.preventDefault();
            try {
              scholar.name = document.getElementById('info-edit-name').value.trim();
              scholar.designation = document.getElementById('info-edit-desig').value.trim();
              scholar.courseName = document.getElementById('info-edit-course').value.trim();
              scholar.admissionYear = document.getElementById('info-edit-year').value.trim();
              scholar.admissionDate = document.getElementById('info-edit-admdate').value.trim();
              scholar.supervisor = document.getElementById('info-edit-sup').value.trim();
              scholar.racSupervisor = scholar.supervisor;
              scholar.coSupervisor = document.getElementById('info-edit-cosup').value.trim();
              scholar.researchTopic = document.getElementById('info-edit-topic').value.trim();
              scholar.thesisTitle = scholar.researchTopic;

              await VaultDB.put('students', scholar);
              await VaultDB.logStudentModification(regNo, 'PROFILE_EDITED', `Updated profile fields (Course: ${scholar.courseName}, Designation: ${scholar.designation}, Supervisor: ${scholar.supervisor}).`, session.name);
              appController.showToast('Student information updated successfully.', 'success');
              UI.closeModal();
              appController.navigateTo('phd_profile_detail');
            } catch (err) {
              appController.showToast(err.message, 'danger');
            }
          };
        };
      }

      // --- Add Manual Modification Note Modal ---
      const addModBtn = document.getElementById('add-modification-entry-btn');
      if (addModBtn) {
        addModBtn.onclick = () => {
          const bodyHtml = `
            <form id="add-mod-entry-form" class="flex-column gap-3" style="font-size: 0.9rem;">
              <p class="text-muted" style="margin-bottom: 0.25rem;">
                Record an official amendment, milestone achievement, or administrative note in this scholar's permanent history log.
              </p>

              <div class="form-group" style="margin-bottom: 0;">
                <label class="form-label" style="font-weight: 700;">Modification Type <span class="text-danger">*</span></label>
                <select id="mod-entry-type" class="form-control" style="padding-left: 0.85rem;">
                  <option value="OFFICIAL_NOTE">Official Note</option>
                  <option value="SUPERVISOR_CHANGE">Supervisor Change / Allocation</option>
                  <option value="COMMITTEE_AMENDMENT">Committee Amendment</option>
                  <option value="MILESTONE_UPDATE">Academic Milestone Update</option>
                  <option value="EXAMINATION_RESULT">Examination Result</option>
                  <option value="STATUS_CHANGE">Academic Status Change</option>
                </select>
              </div>

              <div class="form-group" style="margin-bottom: 0;">
                <label class="form-label" style="font-weight: 700;">Description & Details <span class="text-danger">*</span></label>
                <textarea id="mod-entry-desc" class="form-control" rows="4" placeholder="Enter full details of the modification or decision..." required style="padding: 0.65rem;"></textarea>
              </div>

              <div class="flex justify-end gap-2" style="margin-top: 1rem; border-top: 1px solid var(--border); padding-top: 1rem;">
                <button type="button" class="btn btn-secondary" id="cancel-add-mod-btn">Cancel</button>
                <button type="submit" class="btn btn-primary"><i class="fas fa-plus-circle"></i> Add Log Entry</button>
              </div>
            </form>
          `;

          UI.openModal('Add Modification History Entry', bodyHtml);
          document.getElementById('cancel-add-mod-btn').onclick = UI.closeModal;

          document.getElementById('add-mod-entry-form').onsubmit = async (e) => {
            e.preventDefault();
            const type = document.getElementById('mod-entry-type').value;
            const desc = document.getElementById('mod-entry-desc').value.trim();
            await VaultDB.logStudentModification(regNo, type, desc, session.name || 'Admin');
            appController.showToast('Modification logged successfully.', 'success');
            UI.closeModal();
            appController.navigateTo('phd_profile_detail');
          };
        };
      }

      // --- Record Revised Committee Order Modal ---
      const recordRevisionBtn = document.getElementById('record-rgc-revision-btn');
      if (recordRevisionBtn) {
        recordRevisionBtn.onclick = async () => {
          const scholar = await VaultDB.get('students', regNo);
          if (!scholar) return;

          const currentMembers = [scholar.racMember1, scholar.racMember2, scholar.racMember3, scholar.racMember4, scholar.racMember5].filter(Boolean).join(', ');

          const bodyHtml = `
            <form id="record-revision-form" class="flex-column gap-3" style="font-size: 0.9rem;">
              <div style="background: rgba(147, 51, 234, 0.08); border: 1px solid rgba(147, 51, 234, 0.25); border-radius: var(--radius-sm); padding: 0.85rem;">
                <strong style="color: #9333ea;"><i class="fas fa-rotate"></i> Automatic Revision History Retention:</strong>
                <p style="margin: 0.35rem 0 0 0; font-size: 0.82rem; color: var(--text-muted); line-height: 1.35;">
                  The current active committee (Supervisor: <strong>${scholar.racSupervisor || scholar.supervisor || '-'}</strong>, Members: <strong>${currentMembers || 'None'}</strong>) will be automatically archived into <strong>Committee History</strong>. The new supervisor and members will become the active current record.
                </p>
              </div>

              <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 0.75rem;">
                <div class="form-group" style="margin-bottom: 0;">
                  <label class="form-label" style="font-weight: 700;">New / Updated Supervisor <span class="text-danger">*</span></label>
                  <input type="text" id="rev-edit-sup" class="form-control" value="${scholar.racSupervisor || scholar.supervisor || ''}" required style="padding-left: 0.85rem;">
                </div>
                <div class="form-group" style="margin-bottom: 0;">
                  <label class="form-label" style="font-weight: 700;">Co-Supervisor (Optional)</label>
                  <input type="text" id="rev-edit-cosup" class="form-control" value="${scholar.coSupervisor || ''}" style="padding-left: 0.85rem;">
                </div>
              </div>

              <div class="form-group" style="margin-bottom: 0;">
                <label class="form-label" style="font-weight: 700;">Updated Committee Members (Comma-separated) <span class="text-danger">*</span></label>
                <input type="text" id="rev-edit-members" class="form-control" value="${currentMembers}" placeholder="e.g. Dr. Gaurav Gupta, Dr. Anurag Rana, Dr. Bharti Thakur, Dr. Ravi Kant" required style="padding-left: 0.85rem;">
                <small class="text-muted" style="font-size: 0.78rem;">Enter all active members separated by commas.</small>
              </div>

              <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 0.75rem;">
                <div class="form-group" style="margin-bottom: 0;">
                  <label class="form-label" style="font-weight: 700;">Course Name <span class="text-danger">*</span></label>
                  <input type="text" id="rev-edit-course" class="form-control" value="${scholar.courseName || scholar.specialization || 'PhD Computer Science & Engineering (CSE)'}" required style="padding-left: 0.85rem;">
                </div>
                <div class="form-group" style="margin-bottom: 0;">
                  <label class="form-label" style="font-weight: 700;">Revised Order Ref No <span class="text-danger">*</span></label>
                  <input type="text" id="rev-edit-orderno" class="form-control" placeholder="e.g. SU/YSAICDS/25/120" required style="padding-left: 0.85rem; font-family: monospace;">
                </div>
              </div>

              <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 0.75rem;">
                <div class="form-group" style="margin-bottom: 0;">
                  <label class="form-label" style="font-weight: 700;">Revision / Notification Date <span class="text-danger">*</span></label>
                  <input type="date" id="rev-edit-date" class="form-control" value="${new Date().toISOString().split('T')[0]}" required style="padding-left: 0.85rem;">
                </div>
                <div class="form-group" style="margin-bottom: 0;">
                  <label class="form-label" style="font-weight: 700;">Attach Revised Order Document</label>
                  <input type="file" id="rev-edit-file" class="form-control" accept="application/pdf,image/*" style="padding-left: 0.85rem;">
                </div>
              </div>

              <div class="form-group" style="margin-bottom: 0;">
                <label class="form-label" style="font-weight: 700;">Reason for Revision / Notes <span class="text-danger">*</span></label>
                <textarea id="rev-edit-notes" class="form-control" rows="2" placeholder="e.g. Dr. Ravi Kant replaced Dr. Sriti Thakur; Dr. Bharti Thakur replaced Dr. Piyush Sewal." required style="padding: 0.65rem;"></textarea>
              </div>

              <div class="flex justify-end gap-2" style="margin-top: 1rem; border-top: 1px solid var(--border); padding-top: 1rem;">
                <button type="button" class="btn btn-secondary" id="cancel-rev-btn">Cancel</button>
                <button type="submit" class="btn btn-primary"><i class="fas fa-save"></i> Save Revision & Archive Previous</button>
              </div>
            </form>
          `;

          UI.openModal('Record Revised Supervisor & Committee Allocation Letter', bodyHtml);
          document.getElementById('cancel-rev-btn').onclick = UI.closeModal;

          document.getElementById('record-revision-form').onsubmit = async (e) => {
            e.preventDefault();
            try {
              const newSup = document.getElementById('rev-edit-sup').value.trim();
              const newCoSup = document.getElementById('rev-edit-cosup').value.trim();
              const rawMems = document.getElementById('rev-edit-members').value;
              const members = rawMems.split(',').map(m => m.trim()).filter(Boolean);
              const course = document.getElementById('rev-edit-course').value.trim();
              const orderNo = document.getElementById('rev-edit-orderno').value.trim();
              const dateVal = document.getElementById('rev-edit-date').value;
              const notes = document.getElementById('rev-edit-notes').value.trim();
              const fileInput = document.getElementById('rev-edit-file');

              let fileBase64 = null;
              let fileName = null;
              if (fileInput && fileInput.files && fileInput.files[0]) {
                fileBase64 = await readFileAsBase64(fileInput.files[0]);
                fileName = fileInput.files[0].name;
              }

              const revisionData = {
                supervisor: newSup,
                coSupervisor: newCoSup,
                members: members,
                courseName: course,
                orderNumber: orderNo,
                allocationDate: dateVal,
                rgcRevisionNote: notes,
                fileBase64: fileBase64,
                fileName: fileName
              };

              await VaultDB.archiveCommitteeRevision(regNo, revisionData, session.name);
              appController.showToast('Revised Committee order saved and previous committee archived!', 'success');
              UI.closeModal();
              appController.activePhdTab = 'rac';
              appController.navigateTo('phd_profile_detail');
            } catch (err) {
              appController.showToast(err.message, 'danger');
            }
          };
        };
      }

      // --- Upload Progress Report Notice (Multi-Student) Modal ---
      const uploadNoticeBtn = document.getElementById('upload-progress-notice-btn');
      if (uploadNoticeBtn) {
        uploadNoticeBtn.onclick = async () => {
          if (!Auth.hasPermission('phd.docs.upload')) {
            appController.showToast('Access Denied: You do not have permission to upload PhD documents.', 'danger');
            return;
          }
          const allStudents = await VaultDB.getAll('students');
          const phdStudents = allStudents.filter(s => s && (String(s.type || '').toUpperCase() === 'PHD' || String(s.courseName || s.specialization || s.program || '').toUpperCase().includes('PHD')));

          const bodyHtml = `
            <div id="notice-ingest-wrapper" class="flex-column gap-3 animate-fade-in" style="font-size: 0.95rem;">
              <div style="background: rgba(147, 51, 234, 0.08); border: 1px solid rgba(147, 51, 234, 0.25); border-radius: var(--radius-sm); padding: 0.85rem;">
                <strong style="color: #9333ea;"><i class="fas fa-file-invoice"></i> Multi-Student Semester Progress Report Notice:</strong>
                <p style="margin: 0.35rem 0 0 0; font-size: 0.82rem; color: var(--text-muted); line-height: 1.35;">
                  Upload an official semester progress report notification. The system will read the notice, identify all mentioned PhD scholars, extract their status (<strong>Submitted</strong> or <strong>Not Submitted</strong>), and update every scholar's profile in their respective dedicated records.
                </p>
              </div>

              <div id="notice-dropzone" style="border: 2px dashed #9333ea; border-radius: var(--radius-md); padding: 2rem 1.5rem; text-align: center; background: rgba(147, 51, 234, 0.02); cursor: pointer;">
                <i class="fas fa-cloud-arrow-up" style="font-size: 2.8rem; color: #9333ea; margin-bottom: 0.5rem;"></i>
                <div style="font-weight: 700; color: var(--text);">Drop Progress Report Notice PDF / Image Here</div>
                <button type="button" class="btn btn-primary btn-sm" style="margin-top: 1rem; background: #9333ea; border-color: #9333ea;" onclick="document.getElementById('notice-file-input').click()">
                  <i class="fas fa-folder-open"></i> Browse Notice File
                </button>
                <input type="file" id="notice-file-input" class="d-none" accept="application/pdf,image/*">
              </div>

              <div id="notice-preview-block" class="d-none flex-column gap-2">
                <div class="flex justify-between align-center">
                  <h5 style="color: var(--primary); margin: 0;"><i class="fas fa-users-viewfinder"></i> Recognized Scholars & Status</h5>
                  <span class="badge badge-info" id="notice-rec-count">0 Scholars Detected</span>
                </div>
                <div class="table-container" style="max-height: 250px; overflow-y: auto;">
                  <table class="data-table" style="font-size: 0.85rem;">
                    <thead>
                      <tr>
                        <th>Registration No</th>
                        <th>Scholar Name</th>
                        <th>Semester</th>
                        <th>Detected Status</th>
                      </tr>
                    </thead>
                    <tbody id="notice-rec-table-body"></tbody>
                  </table>
                </div>
              </div>

              <div class="flex justify-end gap-2" style="margin-top: 1rem; border-top: 1px solid var(--border); padding-top: 1rem;">
                <button type="button" class="btn btn-secondary" id="cancel-notice-btn">Cancel</button>
                <button type="button" class="btn btn-primary" id="confirm-notice-btn" style="background: #9333ea; border-color: #9333ea;" disabled>
                  <i class="fas fa-check-double"></i> Update All Student Profiles
                </button>
              </div>
            </div>
          `;

          UI.openModal('Upload Progress Report Notice (Multi-Student)', bodyHtml);
          document.getElementById('cancel-notice-btn').onclick = UI.closeModal;

          const fileInput = document.getElementById('notice-file-input');
          const dropzone = document.getElementById('notice-dropzone');
          const previewBlock = document.getElementById('notice-preview-block');
          const recCount = document.getElementById('notice-rec-count');
          const recTableBody = document.getElementById('notice-rec-table-body');
          const confirmBtn = document.getElementById('confirm-notice-btn');

          let parsedNotice = null;
          let noticeFileBase64 = null;

          const processNoticeFile = async (file) => {
            if (!file) return;
            try {
              appController.showToast('Reading progress report notice...', 'info');
              noticeFileBase64 = await readFileAsBase64(file);
              const text = await extractTextFromFile(noticeFileBase64);
              if (!text || text.trim().length < 10) {
                appController.showToast('Could not extract text from document.', 'warning');
                return;
              }

              parsedNotice = SmartDocumentClassifier.parseProgressNotice(text, phdStudents);
              parsedNotice.fileBase64 = noticeFileBase64;
              parsedNotice.fileName = file.name;

              // If no specific students were matched by name/reg in text, include all PhD students for user selection
              if (parsedNotice.updates.length === 0) {
                parsedNotice.updates = phdStudents.map(s => ({
                  regNo: s.regNo,
                  name: s.name,
                  semester: parsedNotice.semester || '1',
                  status: 'Submitted',
                  remarks: 'Extracted from notice'
                }));
              }

              recCount.innerText = `${parsedNotice.updates.length} Scholars`;
              recTableBody.innerHTML = parsedNotice.updates.map((u, uIdx) => `
                <tr>
                  <td style="font-family: monospace; font-weight: 600;">${u.regNo}</td>
                  <td class="font-semibold">${u.name}</td>
                  <td>Semester ${u.semester}</td>
                  <td>
                    <select class="form-control notice-status-select" data-idx="${uIdx}" style="font-size: 0.82rem; padding: 0.2rem 0.5rem; height: auto;">
                      <option value="Submitted" ${u.status === 'Submitted' ? 'selected' : ''}>Submitted</option>
                      <option value="Not Submitted" ${u.status === 'Not Submitted' ? 'selected' : ''}>Not Submitted</option>
                    </select>
                  </td>
                </tr>
              `).join('');

              dropzone.classList.add('d-none');
              previewBlock.classList.remove('d-none');
              confirmBtn.disabled = false;
            } catch (err) {
              appController.showToast(err.message, 'danger');
            }
          };

          dropzone.ondragover = (e) => { e.preventDefault(); };
          dropzone.ondrop = (e) => {
            e.preventDefault();
            if (e.dataTransfer.files && e.dataTransfer.files[0]) processNoticeFile(e.dataTransfer.files[0]);
          };
          fileInput.onchange = (e) => {
            if (e.target.files && e.target.files[0]) processNoticeFile(e.target.files[0]);
          };

          confirmBtn.onclick = async () => {
            if (!parsedNotice) return;
            try {
              // Read any manual status selections from dropdowns
              document.querySelectorAll('.notice-status-select').forEach(sel => {
                const idx = parseInt(sel.getAttribute('data-idx'));
                if (parsedNotice.updates[idx]) {
                  parsedNotice.updates[idx].status = sel.value;
                }
              });

              confirmBtn.disabled = true;
              confirmBtn.innerHTML = '<i class="fas fa-spinner fa-spin"></i> Updating Profiles...';

              const results = await VaultDB.batchUpdateProgressReports(
                { semester: parsedNotice.semester, orderNumber: parsedNotice.orderNumber, date: parsedNotice.date, fileBase64: parsedNotice.fileBase64, fileName: parsedNotice.fileName },
                parsedNotice.updates,
                session.name
              );

              appController.showToast(`Updated progress report records for ${results.length} scholars across the PhD module!`, 'success');
              UI.closeModal();
              appController.activePhdTab = 'progress';
              appController.navigateTo('phd_profile_detail');
            } catch (err) {
              appController.showToast(err.message, 'danger');
              confirmBtn.disabled = false;
            }
          };
        };
      }

      // --- Update Semester Status Modal (Single Scholar) ---
      const updateSemBtn = document.getElementById('update-sem-status-btn');
      if (updateSemBtn) {
        updateSemBtn.onclick = async () => {
          const scholar = await VaultDB.get('students', regNo);
          if (!scholar) return;

          const bodyHtml = `
            <form id="update-sem-form" class="flex-column gap-3" style="font-size: 0.9rem;">
              <p class="text-muted" style="margin-bottom: 0.25rem;">
                Update the official submission status of a specific semester progress report for ${scholar.name}.
              </p>

              <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(200px, 1fr)); gap: 0.75rem;">
                <div class="form-group" style="margin-bottom: 0;">
                  <label class="form-label" style="font-weight: 700;">Semester <span class="text-danger">*</span></label>
                  <select id="manual-sem-select" class="form-control" style="padding-left: 0.85rem;">
                    <option value="1">Semester 1</option>
                    <option value="2">Semester 2</option>
                    <option value="3">Semester 3</option>
                    <option value="4">Semester 4</option>
                    <option value="5">Semester 5</option>
                    <option value="6">Semester 6</option>
                    <option value="7">Semester 7</option>
                    <option value="8">Semester 8</option>
                  </select>
                </div>
                <div class="form-group" style="margin-bottom: 0;">
                  <label class="form-label" style="font-weight: 700;">Status <span class="text-danger">*</span></label>
                  <select id="manual-sem-status" class="form-control" style="padding-left: 0.85rem;">
                    <option value="Submitted">Submitted</option>
                    <option value="Not Submitted">Not Submitted</option>
                  </select>
                </div>
              </div>

              <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(200px, 1fr)); gap: 0.75rem;">
                <div class="form-group" style="margin-bottom: 0;">
                  <label class="form-label" style="font-weight: 700;">Submission Date</label>
                  <input type="date" id="manual-sem-date" class="form-control" value="${new Date().toISOString().split('T')[0]}" style="padding-left: 0.85rem;">
                </div>
                <div class="form-group" style="margin-bottom: 0;">
                  <label class="form-label" style="font-weight: 700;">Remarks / RGC Evaluation</label>
                  <input type="text" id="manual-sem-remarks" class="form-control" placeholder="e.g. Satisfactory research progress" style="padding-left: 0.85rem;">
                </div>
              </div>

              <div class="flex justify-end gap-2" style="margin-top: 1rem; border-top: 1px solid var(--border); padding-top: 1rem;">
                <button type="button" class="btn btn-secondary" id="cancel-sem-btn">Cancel</button>
                <button type="submit" class="btn btn-primary"><i class="fas fa-save"></i> Save Semester Record</button>
              </div>
            </form>
          `;

          UI.openModal('Update Semester Progress Report Status', bodyHtml);
          document.getElementById('cancel-sem-btn').onclick = UI.closeModal;

          document.getElementById('update-sem-form').onsubmit = async (e) => {
            e.preventDefault();
            const sem = document.getElementById('manual-sem-select').value;
            const status = document.getElementById('manual-sem-status').value;
            const dateVal = document.getElementById('manual-sem-date').value;
            const remVal = document.getElementById('manual-sem-remarks').value.trim();

            if (!Array.isArray(scholar.progressReports)) scholar.progressReports = [];
            let pr = scholar.progressReports.find(r => String(r.semester) === String(sem));
            if (pr) {
              pr.status = status;
              pr.submissionDate = dateVal || '-';
              if (remVal) pr.remarks = remVal;
            } else {
              scholar.progressReports.push({
                id: scholar.progressReports.length + 1,
                semester: sem,
                status: status,
                submissionDate: dateVal || '-',
                remarks: remVal || 'Updated manually',
                file: null
              });
            }

            await VaultDB.put('students', scholar);
            await VaultDB.logStudentModification(regNo, 'PROGRESS_UPDATED', `Semester ${sem} status marked as '${status}'.`, session.name);
            appController.showToast(`Semester ${sem} updated as ${status}.`, 'success');
            UI.closeModal();
            appController.activePhdTab = 'progress';
            appController.navigateTo('phd_profile_detail');
          };
        };
      }

      // Re-scan Committee Order Button Trigger
      const rescanRgcBtn = document.getElementById('rescan-rgc-order-btn');
      if (rescanRgcBtn) {
        rescanRgcBtn.onclick = async () => {
          try {
            const scholar = await VaultDB.get('students', regNo);
            if (!scholar) return;
            const docBase64 = scholar.racCommitteeOrder || (scholar.vault?.racCommitteeOrder?.fileBase64);
            if (!docBase64) {
              appController.showToast('No Committee Order Document found to scan.', 'warning');
              return;
            }

            rescanRgcBtn.disabled = true;
            rescanRgcBtn.innerHTML = '<i class="fas fa-spinner fa-spin"></i> Reading Document...';
            appController.showToast('Scanning uploaded Committee Order Document...', 'info');

            const text = await extractTextFromFile(docBase64);
            if (!text || text.trim().length < 10) {
              rescanRgcBtn.disabled = false;
              rescanRgcBtn.innerHTML = '<i class="fas fa-wand-magic-sparkles"></i> Re-scan Document';
              appController.showToast('Could not extract text from the document. Please check the file.', 'warning');
              return;
            }

            const extracted = SmartDocumentClassifier.extractAllFields(text, scholar.name);
            let updatedCount = 0;
            const fields = ['racSupervisor', 'coSupervisor', 'racMember1', 'racMember2', 'racMember3', 'racMember4', 'racMember5', 'racExternal', 'racChairman', 'guideAllocationDate', 'orderNumber', 'rgcRevisionNote', 'researchTopic'];
            fields.forEach(f => {
              if (extracted[f] && String(extracted[f]).trim()) {
                scholar[f] = String(extracted[f]).trim();
                if (f === 'racSupervisor' && !scholar.supervisor) scholar.supervisor = scholar[f];
                if (f === 'researchTopic' && !scholar.thesisTitle) scholar.thesisTitle = scholar[f];
                updatedCount++;
              }
            });

            if (extracted.racMembers && extracted.racMembers.length > 0) {
              scholar.racMembers = extracted.racMembers;
            }
            if (extracted.specialization && !scholar.specialization) scholar.specialization = extracted.specialization;
            if (extracted.department && !scholar.department) scholar.department = extracted.department;

            // CRITICAL: Clean up any mistakenly assumed external expert if none was extracted
            if (!extracted.racExternal && scholar.racExternal && (scholar.racExternal === 'Dr. Ravi Kant' || scholar.racExternal === 'Dr. Bharti Thakur')) {
              delete scholar.racExternal;
            }

            if (updatedCount > 0) {
              await VaultDB.put('students', scholar);
              const session = Auth.getCurrentSession();
              await VaultDB.addLog(session.username, session.name, 'RESCAN_RGC_ORDER', `Re-scanned Committee Order for ${scholar.name}: updated ${updatedCount} fields.`);
              appController.showToast(`Extracted and updated ${updatedCount} committee fields!`, 'success');
              appController.navigateTo('phd_profile_detail');
            } else {
              rescanRgcBtn.disabled = false;
              rescanRgcBtn.innerHTML = '<i class="fas fa-wand-magic-sparkles"></i> Re-scan Document';
              appController.showToast('Scanned document, but no new member names were found. You can use Edit Committee Members to enter them.', 'warning');
            }
          } catch (err) {
            console.error('Re-scan failed:', err);
            if (rescanRgcBtn) {
              rescanRgcBtn.disabled = false;
              rescanRgcBtn.innerHTML = '<i class="fas fa-wand-magic-sparkles"></i> Re-scan Document';
            }
            appController.showToast(`Re-scan error: ${err.message}`, 'danger');
          }
        };
      }

      // Auto-extract RGC members if Committee Order is uploaded but members not yet populated
      setTimeout(async () => {
        try {
          const fresh = await VaultDB.get('students', regNo);
          if (!fresh || (fresh.racMember1 && fresh.racMember4)) return;
          const docData = fresh.racCommitteeOrder || (fresh.vault?.racCommitteeOrder?.fileBase64);
          if (!docData) return;
          const text = await extractTextFromFile(docData);
          if (!text || text.trim().length < 10) return;
          const extracted = SmartDocumentClassifier.extractAllFields(text, fresh.name);
          let updated = false;
          ['racSupervisor', 'coSupervisor', 'racMember1', 'racMember2', 'racMember3', 'racMember4', 'racMember5', 'racExternal', 'racChairman', 'guideAllocationDate', 'orderNumber', 'rgcRevisionNote', 'researchTopic'].forEach(f => {
            if (extracted[f] && String(extracted[f]).trim() && !fresh[f]) {
              fresh[f] = String(extracted[f]).trim();
              if (f === 'racSupervisor' && !fresh.supervisor) fresh.supervisor = fresh[f];
              if (f === 'researchTopic' && !fresh.thesisTitle) fresh.thesisTitle = fresh[f];
              updated = true;
            }
          });
          if (extracted.racMembers && extracted.racMembers.length > 0 && (!fresh.racMembers || fresh.racMembers.length < 5)) {
            fresh.racMembers = extracted.racMembers;
            updated = true;
          }
          if (extracted.specialization && !fresh.specialization) { fresh.specialization = extracted.specialization; updated = true; }
          if (extracted.department && !fresh.department) { fresh.department = extracted.department; updated = true; }
          if (!extracted.racExternal && fresh.racExternal && (fresh.racExternal === 'Dr. Ravi Kant' || fresh.racExternal === 'Dr. Bharti Thakur')) {
            delete fresh.racExternal;
            updated = true;
          }
          if (updated) {
            await VaultDB.put('students', fresh);
            console.log('Auto-extracted RGC members for scholar from existing Committee Order document.');
            appController.navigateTo('phd_profile_detail');
          }
        } catch (autoErr) {
          console.warn('Auto RGC extraction pass failed:', autoErr);
        }
      }, 400);

      // Add Examination Log
      const addExamBtn = document.getElementById('add-exam-record-btn');
      if (addExamBtn) {
        addExamBtn.onclick = () => {
          const bodyHtml = `
            <form id="add-exam-form">
              <div class="form-group">
                <label class="form-label">Reference Letter Number</label>
                <input type="text" id="ex-ref" class="form-control" placeholder="e.g. EXAM/PHD/9530" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Marks Sent to Examination Dept</label>
                <input type="text" id="ex-marks" class="form-control" placeholder="e.g. 95/100" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Date Sent</label>
                <input type="date" id="ex-date" class="form-control" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Remarks / Description</label>
                <input type="text" id="ex-remarks" class="form-control" placeholder="e.g. Coursework marks compiled" style="padding-left: 1rem;">
              </div>
              <div class="flex justify-end gap-2" style="margin-top: 1.5rem;">
                <button type="button" class="btn btn-secondary" id="cancel-add-exam">Cancel</button>
                <button type="submit" class="btn btn-primary">Save Log</button>
              </div>
            </form>
          `;
          openModal('Add Examination Dispatch Log', bodyHtml);
          document.getElementById('cancel-add-exam').onclick = closeModal;

          document.getElementById('add-exam-form').onsubmit = async (e) => {
            e.preventDefault();
            try {
              const p = await VaultDB.get('students', regNo);
              if (p) {
                if (!p.examRecords) p.examRecords = [];
                const refNo = document.getElementById('ex-ref').value.trim();
                const marksSent = document.getElementById('ex-marks').value.trim();
                const dateSent = document.getElementById('ex-date').value;
                const remarks = document.getElementById('ex-remarks').value.trim();

                p.examRecords.push({ id: Date.now(), refNo, marksSent, dateSent, remarks });
                await VaultDB.put('students', p);

                await VaultDB.addLog(session.username, session.name, 'ADD_PHD_EXAM_LOG', `Logged exam marks dispatch ${refNo} for candidate ${p.name}`);
                appController.showToast('Examination log saved.', 'success');
                closeModal();
                appController.navigateTo('phd_profile_detail');
              }
            } catch (err) {
              appController.showToast(err.message, 'danger');
            }
          };
        };
      }

      // Add Progress Report Modal Trigger
      const addReportBtn = document.getElementById('add-progress-report-btn');
      if (addReportBtn) {
        addReportBtn.onclick = () => {
          const bodyHtml = `
            <form id="add-report-form">
              <div class="form-group">
                <label class="form-label">Report Serial Number</label>
                <input type="number" id="pr-id" class="form-control" value="1" min="1" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Semester / Term</label>
                <input type="text" id="pr-sem" class="form-control" placeholder="e.g. 1" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Submission Date</label>
                <input type="date" id="pr-date" class="form-control" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Remarks</label>
                <input type="text" id="pr-remarks" class="form-control" placeholder="Progress is satisfactory" style="padding-left: 1rem;">
              </div>
              <div class="form-group">
                <label class="form-label">Approval Status</label>
                <select id="pr-status" class="form-control" style="padding-left: 1rem;">
                  <option value="approved">Approved</option>
                  <option value="pending">Pending Review</option>
                </select>
              </div>
              <div class="form-group">
                <label class="form-label">Upload Report (PDF/Image - Required)</label>
                <input type="file" id="pr-file" class="form-control" style="padding-left: 1rem;" required accept="application/pdf,image/*">
              </div>
              <div class="flex justify-end gap-2" style="margin-top: 1.5rem;">
                <button type="button" class="btn btn-secondary" id="cancel-add-report">Cancel</button>
                <button type="submit" class="btn btn-primary">Upload Report</button>
              </div>
            </form>
          `;
          openModal('Upload Scholar Progress Report', bodyHtml);
          document.getElementById('cancel-add-report').onclick = closeModal;

          document.getElementById('add-report-form').onsubmit = async (e) => {
            e.preventDefault();
            const fileInput = document.getElementById('pr-file');
            if (fileInput.files.length === 0) return;

            try {
              const base64 = await readFileAsBase64(fileInput.files[0]);
              const p = await VaultDB.get('students', regNo);
              if (p) {
                if (!p.progressReports) p.progressReports = [];
                
                const id = parseInt(document.getElementById('pr-id').value);
                const semester = document.getElementById('pr-sem').value.trim();
                const submissionDate = document.getElementById('pr-date').value;
                const remarks = document.getElementById('pr-remarks').value.trim();
                const status = document.getElementById('pr-status').value;

                p.progressReports.push({ id, semester, submissionDate, remarks, status, file: base64 });
                await VaultDB.put('students', p);

                await VaultDB.addLog(session.username, session.name, 'UPLOAD_PROGRESS_REPORT', `Uploaded progress report #${id} for candidate ${p.name}`);
                appController.showToast('Progress report uploaded successfully.', 'success');
                closeModal();
                appController.navigateTo('phd_profile_detail');
              }
            } catch (err) {
              appController.showToast(err.message, 'danger');
            }
          };
        };
      }

      // Delete Progress Report
      document.querySelectorAll('.delete-progress-report').forEach(btn => {
        btn.onclick = async () => {
          const reportId = parseInt(btn.getAttribute('data-id'));
          if (confirm('Delete this progress report?')) {
            const p = await VaultDB.get('students', regNo);
            if (p) {
              p.progressReports = p.progressReports.filter(pr => pr.id !== reportId);
              await VaultDB.put('students', p);
              await VaultDB.addLog(session.username, session.name, 'DELETE_PROGRESS_REPORT', `Deleted progress report #${reportId} for candidate ${p.name}`);
              appController.showToast('Progress report deleted.', 'success');
              appController.navigateTo('phd_profile_detail');
            }
          }
        };
      });

      // PhD Repository Folder Document Upload
      const phdRepoUploadBtn = document.getElementById('phd-repo-upload-btn');
      if (phdRepoUploadBtn) {
        phdRepoUploadBtn.onclick = () => {
          const slotOpts = DOCUMENT_SLOT_DEFINITIONS.map(def => `<option value="${def.key}">${def.label}</option>`).join('');
          const bodyHtml = `
            <form id="phd-upload-doc-form">
              <div class="form-group">
                <label class="form-label">PhD Document Category</label>
                <select id="repo-doc-type" class="form-control" style="padding-left: 1rem;">
                  ${slotOpts}
                </select>
              </div>
              <div class="form-group">
                <label class="form-label">Custom Display Name (Optional)</label>
                <input type="text" id="repo-doc-name" class="form-control" placeholder="Leave blank to use file name" style="padding-left: 1rem;">
              </div>
              <div class="form-group">
                <label class="form-label">Select File</label>
                <input type="file" id="repo-doc-file" class="form-control" style="padding-left: 1rem;" required>
              </div>
              <div class="flex justify-end gap-2" style="margin-top: 1.5rem;">
                <button type="button" class="btn btn-secondary" id="cancel-phd-doc-upload">Cancel</button>
                <button type="submit" class="btn btn-primary">Upload Document</button>
              </div>
            </form>
          `;
          openModal('Upload Scholar Document to Folder', bodyHtml);
          document.getElementById('cancel-phd-doc-upload').onclick = closeModal;

          document.getElementById('phd-upload-doc-form').onsubmit = async (e) => {
            e.preventDefault();
            const fileInput = document.getElementById('repo-doc-file');
            if (fileInput.files.length === 0) return;

            try {
              const file = fileInput.files[0];
              const base64 = await readFileAsBase64(file);
              const p = await VaultDB.get('students', regNo);
              if (p) {
                const slotKey = document.getElementById('repo-doc-type').value || 'customDocument';
                const displayName = document.getElementById('repo-doc-name').value.trim() || file.name;

                await VaultDB.commitDocumentIngestion(regNo, {
                  fileName: displayName,
                  fileBase64: base64,
                  slotKey: slotKey
                }, {}, session);

                appController.showToast('Document archived successfully.', 'success');
                closeModal();
                appController.navigateTo('phd_profile_detail');

                // Trigger AI content scan and profile update
                await window.triggerDocumentAutoExtraction(base64, file.name, regNo, appController);
              }
            } catch (err) {
              appController.showToast(err.message, 'danger');
            }
          };
        };
      }

      // PhD Document Preview Modal Action
      document.querySelectorAll('.preview-phd-doc-btn').forEach(btn => {
        btn.onclick = async () => {
          const docId = btn.getAttribute('data-id');
          const p = await VaultDB.get('students', regNo);
          if (p && p.documents) {
            const doc = p.documents.find(d => d.docId === docId);
            if (doc) {
              const isImg = doc.fileBase64.startsWith('data:image/');
              
              const bodyHtml = `
                <div class="flex flex-column align-center justify-center p-3">
                  ${isImg ? `
                    <img src="${doc.fileBase64}" style="max-width:100%; max-height: 480px; border-radius: 8px; box-shadow: var(--shadow);">
                  ` : `
                    <div class="text-center p-4">
                      <i class="fas fa-file-pdf text-danger" style="font-size: 4rem; margin-bottom: 1rem;"></i>
                      <h3>PDF Preview</h3>
                      <p class="text-muted">Standard browser sandbox policies might block local PDF preview frames. Please download the document.</p>
                      <a href="${doc.fileBase64}" download="${doc.name}" class="btn btn-primary" style="margin-top: 1.5rem;">
                        <i class="fas fa-download"></i> Download File
                      </a>
                    </div>
                  `}
                </div>
              `;
              openModal(`File Preview: ${doc.name}`, bodyHtml);
            }
          }
        };
      });

      // PhD Document Delete
      document.querySelectorAll('.phd-repo-delete-btn').forEach(btn => {
        btn.onclick = async () => {
          const docId = btn.getAttribute('data-id');
          if (confirm('Permanently delete this document from the archive folder?')) {
            const p = await VaultDB.get('students', regNo);
            if (p && p.documents) {
              const doc = p.documents.find(d => d.docId === docId);
              p.documents = p.documents.filter(d => d.docId !== docId);
              await VaultDB.put('students', p);
              await VaultDB.addLog(session.username, session.name, 'DELETE_PHD_DOC', `Deleted document ${doc ? doc.name : docId} from candidate folder: ${p.name}`);
              appController.showToast('Document deleted.', 'success');
              appController.navigateTo('phd_profile_detail');
            }
          }
        };
      });

      // Replace / Upload New Version Action
      document.querySelectorAll('.phd-repo-replace-input').forEach(input => {
        input.onchange = async (e) => {
          const docId = input.getAttribute('data-id');
          const file = e.target.files[0];
          if (!file) return;

          try {
            appController.showToast('Uploading new version...', 'info');
            const base64 = await readFileAsBase64(file);
            const p = await VaultDB.get('students', regNo);
            
            if (p && p.documents) {
              const doc = p.documents.find(d => d.docId === docId);
              if (doc) {
                if (!doc.versions) doc.versions = [];
                doc.versions.push({
                  version: doc.version || 1,
                  name: doc.name,
                  uploadDate: doc.uploadDate,
                  fileBase64: doc.fileBase64,
                  uploadedBy: session.name
                });

                doc.name = file.name;
                doc.version = (doc.version || 1) + 1;
                doc.uploadDate = new Date().toISOString();
                doc.fileBase64 = base64;

                await VaultDB.put('students', p);
                await VaultDB.addLog(session.username, session.name, 'REPLACE_PHD_DOC', `Replaced document with new version: ${file.name} (v${doc.version}) for candidate ${p.name}`);
                
                appController.showToast('Document replaced and version history updated.', 'success');
                appController.navigateTo('phd_profile_detail');

                // Trigger AI content scan and profile update
                await window.triggerDocumentAutoExtraction(base64, file.name, regNo, appController);
              }
            }
          } catch (err) {
            appController.showToast(err.message, 'danger');
          }
        };
      });

      // View Version History Modal Action
      document.querySelectorAll('[id^="view-doc-history-"]').forEach(badge => {
        badge.onclick = async () => {
          const docId = badge.id.replace('view-doc-history-', '');
          const p = await VaultDB.get('students', regNo);
          if (p && p.documents) {
            const doc = p.documents.find(d => d.docId === docId);
            if (doc) {
              const history = doc.versions || [];
              const bodyHtml = `
                <div class="flex-column gap-2">
                  <h4 style="margin-bottom: 0.5rem; border-bottom: 1px solid var(--border); padding-bottom: 0.25rem;">Active File (Current Version)</h4>
                  <div class="flex justify-between align-center p-2" style="background-color: var(--primary-light); border-radius: 8px; flex-wrap: wrap; gap: 0.5rem;">
                    <div>
                      <strong>${doc.name}</strong> <span class="badge badge-success">v${doc.version || 1}</span>
                      <div class="text-muted" style="font-size: 0.8rem;">Uploaded on ${new Date(doc.uploadDate).toLocaleString()} by System</div>
                    </div>
                    <div class="flex gap-1 align-center">
                      <button class="btn btn-secondary btn-sm" onclick="window.viewDocument('${doc.fileBase64.replace(/'/g, "\\'")}', '${doc.name.replace(/'/g, "\\'")}')" title="Show"><i class="fas fa-eye"></i></button>
                      <button class="btn btn-secondary btn-sm" onclick="window.printDocument('${doc.fileBase64.replace(/'/g, "\\'")}', '${doc.name.replace(/'/g, "\\'")}')" title="Print"><i class="fas fa-print"></i></button>
                      <button class="btn btn-secondary btn-sm" onclick="window.downloadDocument('${doc.fileBase64.replace(/'/g, "\\'")}', '${doc.name.replace(/'/g, "\\'")}')" title="Download"><i class="fas fa-download"></i></button>
                    </div>
                  </div>

                  <h4 style="margin: 1rem 0 0.5rem 0; border-bottom: 1px solid var(--border); padding-bottom: 0.25rem;">Older Archived Versions</h4>
                  ${history.length === 0 ? `
                    <p class="text-muted text-center" style="padding: 1rem;">No prior versions recorded for this document.</p>
                  ` : history.map(h => `
                    <div class="flex justify-between align-center p-2" style="border-bottom: 1px dashed var(--border); flex-wrap: wrap; gap: 0.5rem;">
                      <div>
                        <strong>${h.name}</strong> <span class="badge badge-secondary">v${h.version}</span>
                        <div class="text-muted" style="font-size: 0.8rem;">Uploaded on ${new Date(h.uploadDate).toLocaleString()} by ${h.uploadedBy || 'Admin'}</div>
                      </div>
                      <div class="flex gap-1 align-center">
                        <button class="btn btn-secondary btn-sm" onclick="window.viewDocument('${h.fileBase64.replace(/'/g, "\\'")}', '${h.name.replace(/'/g, "\\'")}')" title="Show"><i class="fas fa-eye"></i></button>
                        <button class="btn btn-secondary btn-sm" onclick="window.printDocument('${h.fileBase64.replace(/'/g, "\\'")}', '${h.name.replace(/'/g, "\\'")}')" title="Print"><i class="fas fa-print"></i></button>
                        <button class="btn btn-secondary btn-sm" onclick="window.downloadDocument('${h.fileBase64.replace(/'/g, "\\'")}', '${h.name.replace(/'/g, "\\'")}')" title="Download"><i class="fas fa-download"></i></button>
                      </div>
                    </div>
                  `).join('')}
                </div>
              `;
              openModal(`Version History: ${doc.name}`, bodyHtml);
            }
          }
        };
      });

      // Discontinuation Notice upload
      const disconUpload = document.getElementById('phd-upload-discon-notice');
      if (disconUpload) {
        disconUpload.onchange = async (e) => {
          const file = e.target.files[0];
          if (!file) return;
          try {
            appController.showToast('Uploading notice...', 'info');
            const base64 = await readFileAsBase64(file);
            const p = await VaultDB.get('students', regNo);
            if (p) {
              p.discontinuationNotice = {
                name: file.name,
                uploadDate: new Date().toLocaleDateString('en-GB'),
                fileBase64: base64
              };
              await VaultDB.put('students', p);
              await VaultDB.addLog(session.username, session.name, 'UPLOAD_DISCON_NOTICE', `Uploaded discontinuation notice ${file.name} for candidate ${p.name}`);
              appController.showToast('Discontinuation notice uploaded successfully.', 'success');
              appController.navigateTo('phd_profile_detail');
              
              // Trigger AI content scan and profile update
              await window.triggerDocumentAutoExtraction(base64, file.name, regNo, appController);
            }
          } catch (err) {
            appController.showToast(err.message, 'danger');
          }
        };
      }

      // Discontinuation Notice delete
      const disconDelete = document.getElementById('delete-discon-notice-btn');
      if (disconDelete) {
        disconDelete.onclick = async () => {
          if (!confirm('Are you sure you want to delete the discontinuation notice?')) return;
          try {
            const p = await VaultDB.get('students', regNo);
            if (p) {
              const oldName = p.discontinuationNotice ? p.discontinuationNotice.name : '';
              p.discontinuationNotice = null;
              await VaultDB.put('students', p);
              await VaultDB.addLog(session.username, session.name, 'DELETE_DISCON_NOTICE', `Deleted discontinuation notice ${oldName} for candidate ${p.name}`);
              appController.showToast('Discontinuation notice deleted.', 'success');
              appController.navigateTo('phd_profile_detail');
            }
          } catch (err) {
            appController.showToast(err.message, 'danger');
          }
        };
      }

      // Vault upload inputs
      document.querySelectorAll('.vault-upload-input').forEach(input => {
        input.onchange = async (e) => {
          const key = input.getAttribute('data-key');
          const file = e.target.files[0];
          if (!file) return;

          try {
            appController.showToast(`Uploading ${file.name}...`, 'info');
            const base64 = await readFileAsBase64(file);
            const p = await VaultDB.get('students', regNo);
            if (p) {
              if (!p.vault) p.vault = {};
              p.vault[key] = {
                name: file.name,
                uploadDate: new Date().toISOString(),
                fileBase64: base64
              };
              // Sync legacy fields
              if (key === 'guideLetter') p.guideAllocationLetter = base64;
              if (key === 'synopsisApproval') p.synopsisApproval = base64;

              await VaultDB.put('students', p);
              await VaultDB.addLog(
                session.username,
                session.name,
                'UPLOAD_VAULT_DOC',
                `Uploaded vault document: ${file.name} for candidate ${p.name} (slot: ${key})`
              );
              appController.showToast('Document uploaded successfully.', 'success');
              appController.navigateTo('phd_profile_detail');
            }
          } catch (err) {
            appController.showToast(err.message, 'danger');
          }
        };
      });

      // Vault document delete
      document.querySelectorAll('.delete-vault-doc-btn').forEach(btn => {
        btn.onclick = async () => {
          const key = btn.getAttribute('data-key');
          if (!confirm('Are you sure you want to delete this document from the vault?')) return;

          try {
            const p = await VaultDB.get('students', regNo);
            if (p) {
              const oldName = p.vault && p.vault[key] ? p.vault[key].name : '';
              
              // Clear legacy fields if applicable
              if (key === 'guideLetter') p.guideAllocationLetter = '';
              if (key === 'synopsisApproval') p.synopsisApproval = '';
              
              if (!p.vault) p.vault = {};
              p.vault[key] = null;
              
              await VaultDB.put('students', p);
              await VaultDB.addLog(
                session.username,
                session.name,
                'DELETE_VAULT_DOC',
                `Deleted vault document ${oldName} for candidate ${p.name} (slot: ${key})`
              );
              appController.showToast('Document removed from vault.', 'success');
              appController.navigateTo('phd_profile_detail');
            }
          } catch (err) {
            appController.showToast(err.message, 'danger');
          }
        };
      });

      // Vault document preview
      document.querySelectorAll('.preview-vault-doc-btn').forEach(btn => {
        btn.onclick = async () => {
          const key = btn.getAttribute('data-key');
          const p = await VaultDB.get('students', regNo);
          if (p) {
            let doc = null;
            if (p.vault && p.vault[key]) {
              doc = p.vault[key];
            } else if (key === 'guideLetter' && p.guideAllocationLetter) {
              doc = { name: `Guide_Letter_${p.regNo}.pdf`, fileBase64: p.guideAllocationLetter, uploadDate: new Date().toISOString() };
            } else if (key === 'synopsisApproval' && p.synopsisApproval) {
              doc = { name: `Synopsis_Approval_${p.regNo}.pdf`, fileBase64: p.synopsisApproval, uploadDate: new Date().toISOString() };
            }

            if (doc) {
              const isImg = doc.fileBase64.startsWith('data:image/');
              const bodyHtml = `
                <div class="flex flex-column align-center justify-center p-3">
                  ${isImg ? `
                    <img src="${doc.fileBase64}" style="max-width:100%; max-height: 480px; border-radius: 8px; box-shadow: var(--shadow);">
                  ` : `
                    <div class="text-center p-4">
                      <i class="fas fa-file-pdf text-danger" style="font-size: 4rem; margin-bottom: 1rem;"></i>
                      <h3>PDF Preview</h3>
                      <p class="text-muted">Standard browser sandbox policies might block local PDF preview frames. Please download the document.</p>
                      <a href="${doc.fileBase64}" download="${doc.name}" class="btn btn-primary" style="margin-top: 1.5rem;">
                        <i class="fas fa-download"></i> Download File
                      </a>
                    </div>
                  `}
                </div>
              `;
              openModal(`Vault File Preview: ${doc.name}`, bodyHtml);
            }
          }
        };
      });

      // Add Vault Marks
      const addMarksBtn = document.getElementById('add-vault-marks-btn');
      if (addMarksBtn) {
        addMarksBtn.onclick = () => {
          const bodyHtml = `
            <form id="add-vault-marks-form">
              <div class="form-group">
                <label class="form-label">Semester Number</label>
                <input type="number" id="marks-sem" class="form-control" min="1" max="10" placeholder="e.g. 1" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Upload Marks Sheet (PDF/Image)</label>
                <input type="file" id="marks-file" class="form-control" style="padding-left: 1rem;" required accept="application/pdf,image/*">
              </div>
              <div class="flex justify-end gap-2" style="margin-top: 1.5rem;">
                <button type="button" class="btn btn-secondary" id="cancel-add-marks">Cancel</button>
                <button type="submit" class="btn btn-primary">Upload Marks</button>
              </div>
            </form>
          `;
          openModal('Upload Semester Marks', bodyHtml);
          document.getElementById('cancel-add-marks').onclick = closeModal;

          document.getElementById('add-vault-marks-form').onsubmit = async (e) => {
            e.preventDefault();
            const fileInput = document.getElementById('marks-file');
            if (fileInput.files.length === 0) return;

            try {
              const sem = parseInt(document.getElementById('marks-sem').value);
              const file = fileInput.files[0];
              const base64 = await readFileAsBase64(file);
              const p = await VaultDB.get('students', regNo);
              if (p) {
                if (!p.phdMarks) p.phdMarks = [];
                
                // Remove existing marks for the same semester to prevent duplicates
                p.phdMarks = p.phdMarks.filter(m => m.semester !== sem);

                p.phdMarks.push({
                  id: Date.now(),
                  semester: sem,
                  name: file.name,
                  fileBase64: base64,
                  uploadDate: new Date().toISOString()
                });
                // Sort by semester ascending
                p.phdMarks.sort((a, b) => a.semester - b.semester);

                await VaultDB.put('students', p);
                await VaultDB.addLog(
                  session.username,
                  session.name,
                  'UPLOAD_PHD_MARKS',
                  `Uploaded marks sheet for Semester ${sem} for candidate ${p.name}`
                );
                appController.showToast('Semester marks sheet uploaded.', 'success');
                closeModal();
                appController.navigateTo('phd_profile_detail');

                // Trigger AI content scan and profile update
                await window.triggerDocumentAutoExtraction(base64, file.name, regNo, appController);
              }
            } catch (err) {
              appController.showToast(err.message, 'danger');
            }
          };
        };
      }

      // Delete Vault Marks
      document.querySelectorAll('.delete-vault-marks-btn').forEach(btn => {
        btn.onclick = async () => {
          const id = parseInt(btn.getAttribute('data-id'));
          if (!confirm('Are you sure you want to delete this marks sheet?')) return;

          try {
            const p = await VaultDB.get('students', regNo);
            if (p) {
              const matched = p.phdMarks ? p.phdMarks.find(m => m.id === id) : null;
              p.phdMarks = p.phdMarks ? p.phdMarks.filter(m => m.id !== id) : [];
              await VaultDB.put('students', p);
              await VaultDB.addLog(
                session.username,
                session.name,
                'DELETE_PHD_MARKS',
                `Deleted marks sheet for Semester ${matched ? matched.semester : ''} for candidate ${p.name}`
              );
              appController.showToast('Semester marks sheet deleted.', 'success');
              appController.navigateTo('phd_profile_detail');
            }
          } catch (err) {
            appController.showToast(err.message, 'danger');
          }
        };
      });

      // Preview Vault Marks
      document.querySelectorAll('.preview-marks-doc-btn').forEach(btn => {
        btn.onclick = async () => {
          const id = parseInt(btn.getAttribute('data-id'));
          const p = await VaultDB.get('students', regNo);
          if (p && p.phdMarks) {
            const marks = p.phdMarks.find(m => m.id === id);
            if (marks) {
              const isImg = marks.fileBase64.startsWith('data:image/');
              const bodyHtml = `
                <div class="flex flex-column align-center justify-center p-3">
                  ${isImg ? `
                    <img src="${marks.fileBase64}" style="max-width:100%; max-height: 480px; border-radius: 8px; box-shadow: var(--shadow);">
                  ` : `
                    <div class="text-center p-4">
                      <i class="fas fa-file-pdf text-danger" style="font-size: 4rem; margin-bottom: 1rem;"></i>
                      <h3>PDF Preview</h3>
                      <p class="text-muted">Please download the file to view.</p>
                      <a href="${marks.fileBase64}" download="${marks.name}" class="btn btn-primary" style="margin-top: 1.5rem;">
                        <i class="fas fa-download"></i> Download File
                      </a>
                    </div>
                  `}
                </div>
              `;
              openModal(`Marks Preview: Sem ${marks.semester}`, bodyHtml);
            }
          }
        };
      });

      // Add Vault Progress Report
      const addVaultProgressBtn = document.getElementById('add-vault-progress-btn');
      if (addVaultProgressBtn) {
        addVaultProgressBtn.onclick = () => {
          const bodyHtml = `
            <form id="add-vault-report-form">
              <div class="form-group">
                <label class="form-label">Semester / Term Number</label>
                <input type="number" id="vault-pr-sem" class="form-control" min="1" max="10" placeholder="e.g. 1" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Submission Date</label>
                <input type="date" id="vault-pr-date" class="form-control" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Remarks</label>
                <input type="text" id="vault-pr-remarks" class="form-control" placeholder="Progress is satisfactory" style="padding-left: 1rem;">
              </div>
              <div class="form-group">
                <label class="form-label">Approval Status</label>
                <select id="vault-pr-status" class="form-control" style="padding-left: 1rem;">
                  <option value="approved">Approved</option>
                  <option value="pending">Pending Review</option>
                </select>
              </div>
              <div class="form-group">
                <label class="form-label">Upload Report (PDF/Image)</label>
                <input type="file" id="vault-pr-file" class="form-control" style="padding-left: 1rem;" required accept="application/pdf,image/*">
              </div>
              <div class="flex justify-end gap-2" style="margin-top: 1.5rem;">
                <button type="button" class="btn btn-secondary" id="cancel-vault-pr">Cancel</button>
                <button type="submit" class="btn btn-primary">Upload Report</button>
              </div>
            </form>
          `;
          openModal('Upload Progress Report', bodyHtml);
          document.getElementById('cancel-vault-pr').onclick = closeModal;

          document.getElementById('add-vault-report-form').onsubmit = async (e) => {
            e.preventDefault();
            const fileInput = document.getElementById('vault-pr-file');
            if (fileInput.files.length === 0) return;

            try {
              const sem = parseInt(document.getElementById('vault-pr-sem').value);
              const submissionDate = document.getElementById('vault-pr-date').value;
              const remarks = document.getElementById('vault-pr-remarks').value.trim();
              const status = document.getElementById('vault-pr-status').value;
              const file = fileInput.files[0];
              const base64 = await readFileAsBase64(file);
              const p = await VaultDB.get('students', regNo);
              if (p) {
                if (!p.progressReports) p.progressReports = [];
                
                // Remove existing progress reports for the same semester to prevent duplicates
                p.progressReports = p.progressReports.filter(pr => parseInt(pr.semester) !== sem);

                p.progressReports.push({
                  id: Date.now(),
                  semester: sem,
                  submissionDate,
                  remarks,
                  status,
                  file: base64
                });
                // Sort by semester ascending
                p.progressReports.sort((a, b) => parseInt(a.semester) - parseInt(b.semester));

                await VaultDB.put('students', p);
                await VaultDB.addLog(
                  session.username,
                  session.name,
                  'UPLOAD_PROGRESS_REPORT',
                  `Uploaded progress report for Semester ${sem} for candidate ${p.name}`
                );
                appController.showToast('Progress report uploaded successfully.', 'success');
                closeModal();
                appController.navigateTo('phd_profile_detail');

                // Trigger AI content scan and profile update
                await window.triggerDocumentAutoExtraction(base64, file.name, regNo, appController);
              }
            } catch (err) {
              appController.showToast(err.message, 'danger');
            }
          };
        };
      }

      // Delete Vault Progress Report
      document.querySelectorAll('.delete-vault-progress-btn').forEach(btn => {
        btn.onclick = async () => {
          const id = parseInt(btn.getAttribute('data-id'));
          if (!confirm('Are you sure you want to delete this progress report?')) return;

          try {
            const p = await VaultDB.get('students', regNo);
            if (p) {
              const matched = p.progressReports ? p.progressReports.find(pr => pr.id === id) : null;
              p.progressReports = p.progressReports ? p.progressReports.filter(pr => pr.id !== id) : [];
              await VaultDB.put('students', p);
              await VaultDB.addLog(
                session.username,
                session.name,
                'DELETE_PROGRESS_REPORT',
                `Deleted progress report for Semester ${matched ? matched.semester : ''} for candidate ${p.name}`
              );
              appController.showToast('Progress report deleted.', 'success');
              appController.navigateTo('phd_profile_detail');
            }
          } catch (err) {
            appController.showToast(err.message, 'danger');
          }
        };
      });

      // Preview Vault Progress Report
      document.querySelectorAll('.preview-progress-doc-btn').forEach(btn => {
        btn.onclick = async () => {
          const id = parseInt(btn.getAttribute('data-id'));
          const p = await VaultDB.get('students', regNo);
          if (p && p.progressReports) {
            const pr = p.progressReports.find(r => r.id === id);
            if (pr && pr.file) {
              await window.viewDocument(pr.file, `Progress_Report_Sem_${pr.semester}.pdf`);
            }
          }
        };
      });
    }

    if (viewName === 'faculty') {
      const container = document.getElementById('faculty-view-container');
      const searchInput = document.getElementById('faculty-search-input');
      const typeFilterSelect = document.getElementById('filter-faculty-type');
      const countLabel = document.getElementById('faculty-count-label');
      const gridBtn = document.getElementById('view-mode-grid-btn');
      const tableBtn = document.getElementById('view-mode-table-btn');

      let currentMode = localStorage.getItem('vault_faculty_view_mode') || 'grid';
      let currentPage = 1;
      let pageSize = parseInt(localStorage.getItem('vault_faculty_page_size') || '20', 10);
      if (isNaN(pageSize) || pageSize < 0) pageSize = 20;
      let allFaculty = [];
      let fullFacultyPool = [];
      let allStudents = [];
      let allAssignments = [];
      let facultySummaries = new Map();

      const getSummaryFor = (fac) => facultySummaries.get(fac.facultyId) || {
        students: [],
        explicitAssignments: [],
        totalCount: 0,
        phdCount: 0,
        ugCount: 0,
        pgCount: 0,
        activeCount: 0,
        inactiveCount: 0
      };

      const recomputeSummaries = () => {
        facultySummaries = buildAllFacultySummaries(fullFacultyPool, allStudents, allAssignments);
      };

      const openAssignedStudentProfile = async (entry) => {
        const st = entry?.student || await VaultDB.get('students', entry.regNo).catch(() => null);
        if (!st) {
          appController.showToast('Unable to open student profile.', 'danger');
          return;
        }
        if (entry.category === 'PhD' || String(st.type || '').toUpperCase() === 'PHD') {
          closeModal();
          appController.selectedPhdRegNo = st.regNo;
          appController.activePhdTab = 'profile';
          appController.navigateTo('phd_profile_detail');
          return;
        }

        const cat = entry.category || st.type || 'UG';
        openModal(`Student Profile: ${escHtml(st.name)}`, `
          <div class="flex-column gap-3" style="font-size:0.9rem;">
            <div style="display:grid; grid-template-columns:1fr 1fr; gap:0.75rem; background:var(--background); padding:0.9rem; border-radius:var(--radius-md);">
              <div><strong>Full Name:</strong><br>${escHtml(st.name)}</div>
              <div><strong>Registration Number:</strong><br><span style="font-family:monospace; font-weight:700; color:var(--primary);">${escHtml(st.regNo)}</span></div>
              <div><strong>Category:</strong><br><span class="badge badge-info">${escHtml(cat)}</span></div>
              <div><strong>Programme / Course:</strong><br>${escHtml(st.programme || st.courseName || '-')}</div>
              <div><strong>Semester / Batch:</strong><br>${escHtml([st.semester ? `Sem ${st.semester}` : '', st.batch || ''].filter(Boolean).join(' • ') || '-')}</div>
              <div><strong>Status:</strong><br><span class="badge ${String(st.status || 'active').toLowerCase() === 'active' ? 'badge-success' : 'badge-danger'}">${escHtml(String(st.status || 'active').toUpperCase())}</span></div>
              <div><strong>Email:</strong><br>${escHtml(st.email || '-')}</div>
              <div><strong>Mobile:</strong><br>${escHtml(st.mobile || '-')}</div>
              ${st.rollNo ? `<div><strong>Roll Number:</strong><br>${escHtml(st.rollNo)}</div>` : ''}
              <div><strong>Faculty Assignment(s):</strong><br>${escHtml((entry.assignmentLabels || []).join(', ') || '-')}</div>
            </div>
            <div class="flex justify-end gap-2">
              <button type="button" class="btn btn-secondary" id="fac-stu-modal-close">Close</button>
              <button type="button" class="btn btn-primary" id="fac-stu-open-dir">
                <i class="fas fa-external-link-alt"></i> Open ${escHtml(cat)} Directory
              </button>
            </div>
          </div>
        `);
        document.getElementById('fac-stu-modal-close').onclick = closeModal;
        document.getElementById('fac-stu-open-dir').onclick = () => {
          closeModal();
          appController.navigateTo(cat === 'PG' ? 'pg_students' : 'ug_students');
        };
      };

      const openFacultyProfileModal = async (facId) => {
        if (!Auth.hasPermission('faculty.profile')) {
          appController.showToast('Access Denied: Faculty Profile permission is disabled for your account.', 'danger');
          return;
        }
        const f = allFaculty.find(x => x.facultyId === facId) || await VaultDB.get('faculty', facId);
        if (!f) return;

        [allStudents, allAssignments] = await Promise.all([
          VaultDB.getAll('students').catch(() => allStudents),
          VaultDB.getFacultyStudentAssignments().catch(() => allAssignments)
        ]);
        recomputeSummaries();
        const summary = getSummaryFor(f);

        const modalHtml = `
          <div class="flex-column gap-3">
            <!-- Faculty Header -->
            <div style="display:flex; align-items:center; justify-content:space-between; flex-wrap:wrap; gap:1rem; background:var(--background); padding:1rem; border-radius:var(--radius-md); border:1px solid var(--border);">
              <div style="display:flex; align-items:center; gap:0.9rem;">
                ${f.photo ? `
                  <img src="${escHtml(f.photo)}" alt="${escHtml(f.name)}" style="width:64px; height:64px; border-radius:50%; object-fit:cover; border:2px solid var(--primary);">
                ` : `
                  <div class="user-avatar" style="width:64px; height:64px; font-size:1.4rem; border-radius:50%; background-color:var(--primary-light); color:var(--primary);">${escHtml(f.name.split(' ').map(n=>n[0]).join('').toUpperCase())}</div>
                `}
                <div>
                  <h3 style="margin:0; font-size:1.15rem;">${escHtml(f.name)}</h3>
                  <div class="flex gap-1 align-center flex-wrap" style="margin-top:0.3rem;">
                    ${f.seniorityOrder ? `<span class="badge badge-secondary" style="font-family:monospace;" title="Excel Seniority Sequence">#${escHtml(String(f.seniorityOrder))}</span>` : ''}
                    <span class="badge badge-secondary" style="font-family:monospace;">${escHtml(f.facultyId)}</span>
                    <span class="badge badge-info">${escHtml(f.designation || 'Faculty')}</span>
                    <span class="badge badge-success">${escHtml(f.faculty_type || f.department || 'YSAICDS')}</span>
                    <span class="badge ${String(f.status || 'active').toLowerCase() === 'active' ? 'badge-success' : 'badge-danger'}">${escHtml(String(f.status || 'active').toUpperCase())}</span>
                  </div>
                </div>
              </div>
              <div class="flex gap-2">
                ${Auth.hasPermission('faculty.edit') ? `
                  <button type="button" id="fp-open-assign-btn" class="btn btn-primary btn-sm">
                    <i class="fas fa-user-graduate"></i> Manage Assignments
                  </button>
                ` : ''}
              </div>
            </div>

            <!-- Faculty Credentials Grid -->
            <div style="display:grid; grid-template-columns:repeat(auto-fit, minmax(180px, 1fr)); gap:0.6rem; font-size:0.84rem; padding:0.75rem; border:1px solid var(--border); border-radius:var(--radius-sm);">
              <div><strong>Qualification:</strong><br>${escHtml(f.qualification || '-')}</div>
              <div><strong>Specialization:</strong><br>${escHtml(f.specialization || '-')}</div>
              <div><strong>Official Email:</strong><br>${escHtml(f.email || '-')}</div>
              <div><strong>Mobile:</strong><br>${escHtml(f.mobile || '-')}</div>
              <div><strong>Office Details:</strong><br>${escHtml(f.officeDetails || '-')}</div>
              <div><strong>Joining Date:</strong><br>${escHtml(f.joiningDate || '-')}</div>
            </div>

            ${Auth.hasPermission('faculty.assigned_students.view') ? `
              <!-- Students Under This Faculty Header + Summary Counters -->
              <div style="border-top:2px solid var(--border); padding-top:0.9rem;">
                <div class="flex justify-between align-center flex-wrap gap-2" style="margin-bottom:0.75rem;">
                  <div>
                    <h4 style="margin:0; font-size:1.02rem; color:var(--primary);">
                      <i class="fas fa-users"></i> Students Under This Faculty
                    </h4>
                    <div class="text-muted" style="font-size:0.78rem;">Verified automatically from PhD supervision, academic assignments, and mapping table (unique students).</div>
                  </div>
                  <div class="badge badge-primary" style="font-size:0.86rem; padding:0.4rem 0.75rem;">
                    Total Students: ${summary.totalCount}
                  </div>
                </div>

                <div class="dashboard-grid" style="grid-template-columns:repeat(auto-fit, minmax(110px, 1fr)); gap:0.65rem; margin-bottom:0.85rem;">
                  <div class="widget-card" style="padding:0.7rem;">
                    <div class="widget-info"><span class="widget-title" style="font-size:0.74rem;">Total Unique</span><span class="widget-value" style="font-size:1.25rem;">${summary.totalCount}</span></div>
                  </div>
                  <div class="widget-card" style="padding:0.7rem;">
                    <div class="widget-info"><span class="widget-title" style="font-size:0.74rem;">PhD Scholars</span><span class="widget-value" style="font-size:1.25rem;">${summary.phdCount}</span></div>
                  </div>
                  <div class="widget-card" style="padding:0.7rem;">
                    <div class="widget-info"><span class="widget-title" style="font-size:0.74rem;">UG Students</span><span class="widget-value" style="font-size:1.25rem;">${summary.ugCount}</span></div>
                  </div>
                  <div class="widget-card" style="padding:0.7rem;">
                    <div class="widget-info"><span class="widget-title" style="font-size:0.74rem;">PG Students</span><span class="widget-value" style="font-size:1.25rem;">${summary.pgCount}</span></div>
                  </div>
                </div>

                <!-- Search & Filter Controls -->
                <div class="flex gap-2 flex-wrap align-center" style="background:var(--background); padding:0.7rem; border-radius:var(--radius-sm); margin-bottom:0.75rem;">
                  <div style="flex:2; min-width:190px; position:relative;">
                    <input type="text" id="fp-stu-search" class="form-control" placeholder="Search by Student Name or Reg No..." style="padding-left:2rem; font-size:0.85rem;">
                    <i class="fas fa-search" style="position:absolute; left:0.7rem; top:50%; transform:translateY(-50%); color:var(--text-muted);"></i>
                  </div>
                  <select id="fp-stu-cat" class="form-control" style="flex:1; min-width:120px; padding-left:0.65rem; font-size:0.85rem;">
                    <option value="">All Categories</option>
                    <option value="PhD">PhD</option>
                    <option value="PG">PG</option>
                    <option value="UG">UG</option>
                  </select>
                  <select id="fp-stu-assign" class="form-control" style="flex:1; min-width:155px; padding-left:0.65rem; font-size:0.85rem;">
                    <option value="">All Assignments</option>
                    <option value="research_supervisor">Research Supervisor</option>
                    <option value="co_supervisor">Co-Supervisor</option>
                    <option value="academic_assignment">Academic Assignment</option>
                  </select>
                  <select id="fp-stu-status" class="form-control" style="flex:1; min-width:120px; padding-left:0.65rem; font-size:0.85rem;">
                    <option value="">All Status</option>
                    <option value="active">Active</option>
                    <option value="inactive">Inactive / Past</option>
                  </select>
                </div>

                <div class="table-container" style="max-height:340px; overflow-y:auto;">
                  <table class="data-table" style="font-size:0.84rem;">
                    <thead>
                      <tr>
                        <th>Sr. No.</th>
                        <th>Student Name</th>
                        <th>Registration Number</th>
                        <th>Category</th>
                        <th>Programme</th>
                        <th>Assignment</th>
                        <th>Status</th>
                        <th class="text-right">Profile</th>
                      </tr>
                    </thead>
                    <tbody id="fp-students-tbody"></tbody>
                  </table>
                </div>
              </div>
            ` : `
              <div style="border-top:2px solid var(--border); padding-top:0.9rem;" class="text-muted">
                <i class="fas fa-lock"></i> Viewing assigned students under faculty is disabled for your account.
              </div>
            `}
          </div>
        `;

        openModal(`Faculty Profile: ${escHtml(f.name)}`, modalHtml);

        const stuSearch = document.getElementById('fp-stu-search');
        const stuCat = document.getElementById('fp-stu-cat');
        const stuAssign = document.getElementById('fp-stu-assign');
        const stuStatus = document.getElementById('fp-stu-status');
        const stuTbody = document.getElementById('fp-students-tbody');

        const renderFilteredStudents = () => {
          const q = (stuSearch?.value || '').trim().toLowerCase();
          const catVal = stuCat?.value || '';
          const assignVal = stuAssign?.value || '';
          const statusVal = stuStatus?.value || '';

          const filtered = summary.students.filter(st => {
            if (catVal && st.category !== catVal) return false;
            if (assignVal && !st.assignmentTypes.includes(assignVal)) return false;
            if (statusVal === 'active' && !st.isActive) return false;
            if (statusVal === 'inactive' && st.isActive) return false;
            if (q) {
              const nameMatch = st.name.toLowerCase().includes(q);
              const regMatch = st.regNo.toLowerCase().includes(q);
              const progMatch = st.programme.toLowerCase().includes(q);
              if (!nameMatch && !regMatch && !progMatch) return false;
            }
            return true;
          });

          if (!filtered.length) {
            stuTbody.innerHTML = `<tr><td colspan="8" class="text-center text-muted" style="padding:1.25rem;">${summary.totalCount === 0 ? 'No verified students currently assigned to this faculty member.' : 'No students match the selected search/filter criteria.'}</td></tr>`;
            return;
          }

          stuTbody.innerHTML = filtered.map((st, idx) => `
            <tr>
              <td>${idx + 1}</td>
              <td class="font-semibold">${escHtml(st.name)}</td>
              <td style="font-family:monospace;">${escHtml(st.regNo)}</td>
              <td><span class="badge ${st.category === 'PhD' ? 'badge-primary' : st.category === 'PG' ? 'badge-info' : 'badge-secondary'}">${escHtml(st.category)}</span></td>
              <td>${escHtml(st.programme || '-')}</td>
              <td>
                <div class="flex gap-1 flex-wrap">
                  ${st.assignmentLabels.map(lbl => `<span class="badge badge-info" style="font-size:0.72rem;">${escHtml(lbl)}</span>`).join('')}
                </div>
              </td>
              <td>
                <span class="badge ${st.isActive ? 'badge-success' : 'badge-danger'}" style="font-size:0.72rem;">
                  ${escHtml(st.status.toUpperCase())}
                </span>
              </td>
              <td class="text-right">
                <button type="button" class="btn btn-secondary btn-sm fp-open-stu-btn" data-reg="${escHtml(st.regNo)}" title="Open Student Profile">
                  <i class="fas fa-folder-open"></i> Open
                </button>
              </td>
            </tr>
          `).join('');

          stuTbody.querySelectorAll('.fp-open-stu-btn').forEach(btn => {
            btn.onclick = () => {
              const reg = btn.getAttribute('data-reg');
              const entry = summary.students.find(x => x.regNo === reg);
              if (entry) openAssignedStudentProfile(entry);
            };
          });
        };

        renderFilteredStudents();
        if (stuSearch) stuSearch.addEventListener('input', renderFilteredStudents);
        if (stuCat) stuCat.addEventListener('change', renderFilteredStudents);
        if (stuAssign) stuAssign.addEventListener('change', renderFilteredStudents);
        if (stuStatus) stuStatus.addEventListener('change', renderFilteredStudents);

        const assignBtn = document.getElementById('fp-open-assign-btn');
        if (assignBtn) {
          assignBtn.onclick = () => {
            const trigger = container.querySelector(`.manage-faculty-assignments[data-id="${CSS.escape(f.facultyId)}"]`);
            if (trigger) trigger.click();
          };
        }
      };

      const bindActions = () => {
        if (!container) return;

        container.querySelectorAll('.view-faculty-profile').forEach(btn => {
          btn.onclick = () => {
            const facId = btn.getAttribute('data-id');
            if (facId) openFacultyProfileModal(facId);
          };
        });

        // Edit Faculty
        container.querySelectorAll('.edit-faculty-btn').forEach(btn => {
          btn.onclick = async () => {
            const facultyId = btn.getAttribute('data-id');
            const f = await VaultDB.get('faculty', facultyId);

            const bodyHtml = `
              <form id="edit-faculty-form">
                <div class="form-group">
                  <label class="form-label">Faculty ID (Read-only)</label>
                  <input type="text" class="form-control" value="${f.facultyId}" disabled style="padding-left: 1rem;">
                </div>
                <div class="form-group">
                  <label class="form-label">Full Name</label>
                  <input type="text" id="edit-fac-name" class="form-control" value="${f.name}" style="padding-left: 1rem;" required>
                </div>
                <div class="form-group">
                  <label class="form-label">Faculty Type</label>
                  <select id="edit-fac-type" class="form-control" style="padding-left: 1rem;" required>
                    <option value="CSE" ${f.faculty_type === 'CSE' ? 'selected' : ''}>CSE</option>
                    <option value="Mathematics" ${f.faculty_type === 'Mathematics' ? 'selected' : ''}>Mathematics</option>
                  </select>
                </div>
                <div class="form-group">
                  <label class="form-label">Designation</label>
                  <input type="text" id="edit-fac-des" class="form-control" value="${f.designation}" style="padding-left: 1rem;" required>
                </div>
                <div class="form-group">
                  <label class="form-label">Qualification</label>
                  <input type="text" id="edit-fac-qual" class="form-control" value="${f.qualification || ''}" style="padding-left: 1rem;" required>
                </div>
                <div class="form-group">
                  <label class="form-label">Specialization Area</label>
                  <input type="text" id="edit-fac-spec" class="form-control" value="${f.specialization || ''}" style="padding-left: 1rem;" required>
                </div>
                <div class="form-group">
                  <label class="form-label">Email Address</label>
                  <input type="email" id="edit-fac-email" class="form-control" value="${f.email}" style="padding-left: 1rem;" required>
                </div>
                <div class="form-group">
                  <label class="form-label">Mobile Number</label>
                  <input type="text" id="edit-fac-mobile" class="form-control" value="${f.mobile || ''}" style="padding-left: 1rem;" required>
                </div>
                <div class="form-group">
                  <label class="form-label">Office Details</label>
                  <input type="text" id="edit-fac-office" class="form-control" value="${f.officeDetails || ''}" style="padding-left: 1rem;" required>
                </div>
                <div class="form-group">
                  <label class="form-label">Seniority Position (Uploaded Excel Order)</label>
                  <input type="number" id="edit-fac-seniority" class="form-control" min="1" value="${f.seniorityOrder || ''}" placeholder="Preserve existing sequence" style="padding-left: 1rem;">
                </div>
                <div class="form-group">
                  <label class="form-label">Change Photo (Optional)</label>
                  <input type="file" id="edit-fac-photo" class="form-control" style="padding-left: 1rem;" accept="image/*">
                </div>
                <div class="flex justify-end gap-2" style="margin-top: 1.5rem;">
                  <button type="button" class="btn btn-secondary" id="cancel-edit-fac">Cancel</button>
                  <button type="submit" class="btn btn-primary">Save Changes</button>
                </div>
              </form>
            `;

            openModal(`Edit Faculty: ${f.name}`, bodyHtml);
            document.getElementById('cancel-edit-fac').onclick = closeModal;

            document.getElementById('edit-faculty-form').onsubmit = async (e) => {
              e.preventDefault();
              try {
                const editedOrder = parsePositiveSeniorityOrder(document.getElementById('edit-fac-seniority')?.value);
                const updated = {
                  ...f,
                  name: document.getElementById('edit-fac-name').value.trim(),
                  designation: document.getElementById('edit-fac-des').value.trim(),
                  qualification: document.getElementById('edit-fac-qual').value.trim(),
                  specialization: document.getElementById('edit-fac-spec').value.trim(),
                  email: document.getElementById('edit-fac-email').value.trim(),
                  mobile: document.getElementById('edit-fac-mobile').value.trim(),
                  officeDetails: document.getElementById('edit-fac-office').value.trim(),
                  faculty_type: document.getElementById('edit-fac-type').value,
                  seniorityOrder: editedOrder !== null ? editedOrder : (f.seniorityOrder || null)
                };

                const photoFile = document.getElementById('edit-fac-photo').files[0];
                if (photoFile) {
                  updated.photo = await readFileAsBase64(photoFile);
                }

                await VaultDB.put('faculty', updated);
                await VaultDB.addLog(session.username, session.name, 'EDIT_FACULTY_MEMBER', `Modified Faculty: ${updated.name} (${facultyId})`);
                
                appController.showToast('Faculty profile updated.', 'success');
                closeModal();
                appController.navigateTo('faculty');
              } catch (err) {
                appController.showToast(err.message, 'danger');
              }
            };
          };
        });

        // Delete Faculty
        container.querySelectorAll('.delete-faculty-btn').forEach(btn => {
          btn.onclick = async () => {
            const facultyId = btn.getAttribute('data-id');
            if (confirm(`Permanently delete faculty profile ${facultyId}?`)) {
              await VaultDB.delete('faculty', facultyId);
              await VaultDB.addLog(session.username, session.name, 'DELETE_FACULTY', `Deleted Faculty ID: ${facultyId}`);
              appController.showToast('Faculty deleted successfully.', 'success');
              appController.navigateTo('faculty');
            }
          };
        });

        // Manage Faculty Documents
        container.querySelectorAll('.manage-faculty-docs').forEach(btn => {
          btn.onclick = async () => {
            const facId = btn.getAttribute('data-id');
            const f = await VaultDB.get('faculty', facId);
            const editPermitted = Auth.hasPermission('faculty.docs.upload');
            const deleteFacDocsPermitted = Auth.hasPermission('faculty.edit') || Auth.hasPermission('faculty.docs.upload');
            const downloadFacDocsPermitted = Auth.hasPermission('faculty.docs.download');
            const printFacDocsPermitted = Auth.hasPermission('vault.print');

            const docs = f.documents || [];

            const bodyHtml = `
              <div class="flex-column gap-3">
                ${editPermitted ? `
                  <form id="upload-faculty-doc-form">
                    <h4 style="margin-bottom:1rem; border-bottom:1px solid var(--border); padding-bottom:0.25rem;">Upload Credential File</h4>
                    <div class="form-group">
                      <label class="form-label">Document Display Name</label>
                      <input type="text" id="fac-doc-name" class="form-control" placeholder="e.g. CV, Joining Letter" style="padding-left:1rem;" required>
                    </div>
                    <div class="form-group">
                      <label class="form-label">Select File</label>
                      <input type="file" id="fac-doc-file" class="form-control" style="padding-left:1rem;" required>
                    </div>
                    <button type="submit" class="btn btn-primary btn-sm"><i class="fas fa-upload"></i> Upload Document</button>
                  </form>
                ` : ''}

                <h4 style="margin: 1rem 0 0.5rem 0; border-bottom:1px solid var(--border); padding-bottom:0.25rem;">Credential Archive</h4>
                <div class="table-container">
                  <table class="data-table" style="font-size:0.85rem;">
                    <thead>
                      <tr>
                        <th>Document Name</th>
                        <th>Date Uploaded</th>
                        <th>Action</th>
                      </tr>
                    </thead>
                    <tbody>
                      ${docs.length === 0 ? `
                        <tr><td colspan="3" class="text-center text-muted">No documents uploaded.</td></tr>
                      ` : docs.map(d => `
                        <tr>
                          <td class="font-semibold">${d.name}</td>
                          <td>${new Date(d.date).toLocaleDateString()}</td>
                          <td>
                            <div class="flex gap-1 align-center">
                              <button class="btn btn-secondary btn-sm" onclick="window.viewDocument('${d.file.replace(/'/g, "\\'")}', '${d.name.replace(/'/g, "\\'")}')" title="Show"><i class="fas fa-eye"></i></button>
                              ${printFacDocsPermitted ? `<button class="btn btn-secondary btn-sm" onclick="window.printDocument('${d.file.replace(/'/g, "\\'")}', '${d.name.replace(/'/g, "\\'")}')" title="Print"><i class="fas fa-print"></i></button>` : ''}
                              ${downloadFacDocsPermitted ? `<button class="btn btn-secondary btn-sm" onclick="window.downloadDocument('${d.file.replace(/'/g, "\\'")}', '${d.name.replace(/'/g, "\\'")}')" title="Download"><i class="fas fa-download"></i></button>` : ''}
                              ${deleteFacDocsPermitted ? `<button class="btn btn-danger btn-sm delete-fac-doc" data-id="${d.id}" style="margin-left: 0.5rem;"><i class="fas fa-trash-alt"></i></button>` : ''}
                            </div>
                          </td>
                        </tr>
                      `).join('')}
                    </tbody>
                  </table>
                </div>
              </div>
            `;

            openModal(`Faculty Credentials Portfolio: ${f.name}`, bodyHtml);

            const uploadForm = document.getElementById('upload-faculty-doc-form');
            if (uploadForm) {
              uploadForm.onsubmit = async (e) => {
                e.preventDefault();
                const name = document.getElementById('fac-doc-name').value.trim();
                const fileInput = document.getElementById('fac-doc-file');
                if (fileInput.files.length === 0) return;

                try {
                  const base64 = await readFileAsBase64(fileInput.files[0]);
                  const nextDocs = f.documents || [];
                  nextDocs.push({
                    id: Date.now(),
                    name,
                    date: new Date().toISOString(),
                    file: base64
                  });

                  f.documents = nextDocs;
                  await VaultDB.put('faculty', f);
                  await VaultDB.addLog(session.username, session.name, 'UPLOAD_FACULTY_DOC', `Uploaded document ${name} for Faculty: ${f.name}`);
                  
                  appController.showToast('Document portfolio updated.', 'success');
                  closeModal();
                  appController.navigateTo('faculty');
                } catch (err) {
                  appController.showToast(err.message, 'danger');
                }
              };
            }

            container.querySelectorAll('.delete-fac-doc').forEach(dBtn => {
              dBtn.onclick = async () => {
                const docId = parseInt(dBtn.getAttribute('data-id'));
                if (confirm('Delete document from profile portfolio?')) {
                  const target = f.documents.find(d => d.id === docId);
                  if (target && target.file) await VaultStorage.deleteFile(target.file);
                  f.documents = f.documents.filter(d => d.id !== docId);
                  await VaultDB.put('faculty', f);
                  await VaultDB.addLog(session.username, session.name, 'DELETE_FACULTY_DOC', `Deleted document portfolio item from Faculty: ${f.name}`);
                  appController.showToast('Document deleted.', 'success');
                  closeModal();
                  appController.navigateTo('faculty');
                }
              };
            });
          };
        });

        // Manage Faculty-Student Assignments (Research Supervisor, Co-Supervisor, Academic Assignment)
        container.querySelectorAll('.manage-faculty-assignments').forEach(btn => {
          btn.onclick = async () => {
            const facId = btn.getAttribute('data-id');
            const f = await VaultDB.get('faculty', facId);
            if (!f) return;

            const renderAssignmentsModal = async () => {
              const allStudents = await VaultDB.getAll('students');
              const allAssignments = await VaultDB.getFacultyStudentAssignments();
              const facAssignments = allAssignments.filter(a =>
                a.facultyId === f.facultyId ||
                (f.email && a.facultyEmail && a.facultyEmail.toLowerCase() === f.email.toLowerCase())
              );

              const typeLabels = {
                research_supervisor: 'Research Supervisor',
                co_supervisor: 'Co-Supervisor',
                academic_assignment: 'Academic Assignment'
              };

              const bodyHtml = `
                <div class="flex-column gap-3">
                  <form id="add-faculty-assignment-form">
                    <h4 style="margin-bottom:0.75rem; border-bottom:1px solid var(--border); padding-bottom:0.25rem;">Assign Student to ${f.name}</h4>
                    <div class="form-group">
                      <label class="form-label">Select Student (UG / PG / PhD)</label>
                      <select id="assign-student-regno" class="form-control" style="padding-left:1rem;" required>
                        <option value="">-- Select Student --</option>
                        ${allStudents.map(st => `<option value="${st.regNo}">${st.name} (${st.regNo} - ${st.type})</option>`).join('')}
                      </select>
                    </div>
                    <div class="form-group">
                      <label class="form-label">Assignment Role</label>
                      <select id="assign-role-type" class="form-control" style="padding-left:1rem;" required>
                        <option value="research_supervisor">Research Supervisor</option>
                        <option value="co_supervisor">Co-Supervisor</option>
                        <option value="academic_assignment">Academic Assignment</option>
                      </select>
                    </div>
                    <div class="form-group">
                      <label class="form-label">Faculty Login Email (for RLS Access)</label>
                      <input type="email" id="assign-faculty-email" class="form-control" value="${f.email || ''}" placeholder="faculty@example.com" style="padding-left:1rem;">
                    </div>
                    <div class="form-group">
                      <label class="form-label">Notes (Optional)</label>
                      <input type="text" id="assign-notes" class="form-control" placeholder="e.g. RGC Guide / Coursework Advisor" style="padding-left:1rem;">
                    </div>
                    <button type="submit" class="btn btn-primary btn-sm"><i class="fas fa-link"></i> Assign Student</button>
                  </form>

                  <h4 style="margin: 1rem 0 0.5rem 0; border-bottom:1px solid var(--border); padding-bottom:0.25rem;">Authorized Assigned Students (${facAssignments.length})</h4>
                  <div class="table-container">
                    <table class="data-table" style="font-size:0.85rem;">
                      <thead>
                        <tr>
                          <th>Student Reg No</th>
                          <th>Student Name</th>
                          <th>Role</th>
                          <th class="text-right">Action</th>
                        </tr>
                      </thead>
                      <tbody>
                        ${facAssignments.length === 0 ? `
                          <tr><td colspan="4" class="text-center text-muted">No students assigned yet.</td></tr>
                        ` : facAssignments.map(a => {
                          const st = allStudents.find(s => s.regNo === a.studentRegNo);
                          return `
                            <tr>
                              <td class="font-semibold">${a.studentRegNo}</td>
                              <td>${st ? `${st.name} (${st.type})` : '-'}</td>
                              <td><span class="badge badge-info" style="font-size:0.7rem;">${typeLabels[a.assignmentType] || a.assignmentType}</span></td>
                              <td class="text-right">
                                <button class="btn btn-danger btn-sm remove-assignment-btn" data-id="${a.id}"><i class="fas fa-unlink"></i></button>
                              </td>
                            </tr>
                          `;
                        }).join('')}
                      </tbody>
                    </table>
                  </div>
                </div>
              `;

              openModal(`Student Mapping: ${f.name}`, bodyHtml);

              const form = document.getElementById('add-faculty-assignment-form');
              if (form) {
                form.onsubmit = async (e) => {
                  e.preventDefault();
                  const studentRegNo = document.getElementById('assign-student-regno').value.trim();
                  const assignmentType = document.getElementById('assign-role-type').value;
                  const facultyEmail = document.getElementById('assign-faculty-email').value.trim();
                  const notes = document.getElementById('assign-notes').value.trim();
                  if (!studentRegNo) return;

                  try {
                    await VaultDB.saveFacultyStudentAssignment({
                      studentRegNo,
                      facultyId: f.facultyId,
                      facultyEmail,
                      assignmentType,
                      notes
                    });
                    await VaultDB.addLog(session.username, session.name, 'FACULTY_STUDENT_ASSIGN', `Assigned ${studentRegNo} to ${f.name} (${typeLabels[assignmentType]})`);
                    appController.showToast('Student assigned to faculty successfully.', 'success');
                    allStudents = await VaultDB.getAll('students').catch(() => allStudents);
                    allAssignments = await VaultDB.getFacultyStudentAssignments().catch(() => allAssignments);
                    recomputeSummaries();
                    applyFilters();
                    await renderAssignmentsModal();
                  } catch (err) {
                    appController.showToast(err.message, 'danger');
                  }
                };
              }

              document.querySelectorAll('.remove-assignment-btn').forEach(rBtn => {
                rBtn.onclick = async () => {
                  const id = rBtn.getAttribute('data-id');
                  if (!confirm('Remove this faculty-student assignment?')) return;
                  try {
                    await VaultDB.deleteFacultyStudentAssignment(id);
                    await VaultDB.addLog(session.username, session.name, 'FACULTY_STUDENT_UNASSIGN', `Removed student assignment ${id} from ${f.name}`);
                    appController.showToast('Assignment removed.', 'success');
                    allAssignments = await VaultDB.getFacultyStudentAssignments().catch(() => allAssignments);
                    recomputeSummaries();
                    applyFilters();
                    await renderAssignmentsModal();
                  } catch (err) {
                    appController.showToast(err.message, 'danger');
                  }
                };
              });
            };

            await renderAssignmentsModal();
          };
        });
      };

      const renderFacultyList = (filteredList) => {
        const orderedList = sortFacultyBySeniority(filteredList);
        const totalItems = orderedList.length;
        const totalPages = pageSize === 0 ? 1 : Math.max(1, Math.ceil(totalItems / pageSize));
        if (currentPage > totalPages) currentPage = totalPages;
        if (currentPage < 1) currentPage = 1;
        const startIndex = pageSize === 0 ? 0 : (currentPage - 1) * pageSize;
        const pagedList = pageSize === 0 ? orderedList : orderedList.slice(startIndex, startIndex + pageSize);

        if (countLabel) {
          countLabel.innerText = totalItems === 0
            ? 'Showing 0 faculty members'
            : `Showing ${startIndex + 1}–${startIndex + pagedList.length} of ${totalItems} faculty members (Seniority Order)`;
        }

        const renderPaginationBar = () => {
          if (totalItems === 0) return '';
          return `
            <div class="flex justify-between align-center flex-wrap gap-2" style="margin-top: 1.25rem; padding: 0.75rem 1rem; background: var(--background); border-radius: var(--radius-md); border: 1px solid var(--border); font-size: 0.85rem;">
              <div class="flex align-center gap-2">
                <span class="text-muted">Per page:</span>
                <select id="faculty-page-size-select" class="form-control" style="width: auto; padding: 0.25rem 0.6rem; font-size: 0.85rem;">
                  <option value="10" ${pageSize === 10 ? 'selected' : ''}>10</option>
                  <option value="20" ${pageSize === 20 ? 'selected' : ''}>20</option>
                  <option value="50" ${pageSize === 50 ? 'selected' : ''}>50</option>
                  <option value="0" ${pageSize === 0 ? 'selected' : ''}>All (${totalItems})</option>
                </select>
                <span class="text-muted">Page <strong>${currentPage}</strong> of <strong>${totalPages}</strong></span>
              </div>
              <div class="flex align-center gap-1">
                <button type="button" class="btn btn-secondary btn-sm" id="faculty-prev-page-btn" ${currentPage <= 1 ? 'disabled' : ''}>
                  <i class="fas fa-chevron-left"></i> Prev
                </button>
                <button type="button" class="btn btn-secondary btn-sm" id="faculty-next-page-btn" ${currentPage >= totalPages ? 'disabled' : ''}>
                  Next <i class="fas fa-chevron-right"></i>
                </button>
              </div>
            </div>
          `;
        };

        if (currentMode === 'grid') {
          gridBtn.classList.remove('btn-secondary');
          gridBtn.classList.add('btn-primary');
          tableBtn.classList.remove('btn-primary');
          tableBtn.classList.add('btn-secondary');

          if (pagedList.length === 0) {
            container.innerHTML = `<div class="panel text-center text-muted" style="width: 100%;">No faculty profiles found.</div>`;
          } else {
            container.innerHTML = `
              <div class="user-grid">
                ${pagedList.map((f, idx) => {
                  const summary = getSummaryFor(f);
                  const seqNum = f.seniorityOrder || (startIndex + idx + 1);
                  return `
                  <div class="user-card animate-fade-in">
                    <div class="flex align-center gap-3">
                      ${f.photo ? `
                        <img src="${f.photo}" alt="${f.name}" style="width: 60px; height: 60px; border-radius: 50%; object-fit: cover; border: 2px solid var(--primary);">
                      ` : `
                        <div class="user-avatar" style="width: 60px; height: 60px; font-size: 1.5rem; border-radius: 50%; background-color: var(--primary-light); color: var(--primary);">${f.name.split(' ').map(n=>n[0]).join('').toUpperCase()}</div>
                      `}
                      <div>
                        <h4 class="font-bold" style="font-size: 1.05rem;">${f.name}</h4>
                        <div class="flex gap-1 align-center flex-wrap" style="margin-top: 0.25rem;">
                          <span class="badge badge-secondary" style="font-size: 0.7rem; padding: 0.15rem 0.5rem; font-family: monospace;" title="Excel Seniority Sequence">#${seqNum}</span>
                          <span class="badge badge-info" style="font-size: 0.7rem; padding: 0.15rem 0.5rem;">${f.designation}</span>
                          <span class="badge badge-success" style="font-size: 0.7rem; padding: 0.15rem 0.5rem; background-color: var(--success); color: white;">${f.faculty_type || 'CSE'}</span>
                          <span class="badge badge-primary" style="font-size: 0.7rem; padding: 0.15rem 0.5rem;">Students: ${summary.totalCount}</span>
                        </div>
                      </div>
                    </div>
                    <div class="flex-column gap-1" style="font-size: 0.85rem; margin-top: 0.5rem; border-top: 1px dashed var(--border); padding-top: 0.75rem;">
                      <div><strong>ID:</strong> ${f.facultyId}</div>
                      <div><strong>Qualification:</strong> ${f.qualification || '-'}</div>
                      <div style="white-space: nowrap; overflow: hidden; text-overflow: ellipsis;"><strong>Specialization:</strong> ${f.specialization || '-'}</div>
                      <div><strong>Office Details:</strong> ${f.officeDetails || '-'}</div>
                      <div><strong>Email:</strong> ${f.email || '-'}</div>
                      <div><strong>Phone:</strong> ${f.mobile || '-'}</div>
                      <div><strong>Joining Date:</strong> ${f.joiningDate || '-'}</div>
                      <div><strong>Total Students:</strong> <span class="font-bold" style="color:var(--primary);">${summary.totalCount}</span> ${summary.totalCount > 0 ? `<span class="text-muted" style="font-size:0.78rem;">(${[summary.phdCount ? `${summary.phdCount} PhD` : '', summary.ugCount ? `${summary.ugCount} UG` : '', summary.pgCount ? `${summary.pgCount} PG` : ''].filter(Boolean).join(', ')})</span>` : ''}</div>
                    </div>
                    <div class="flex justify-between align-center gap-1" style="margin-top: auto; border-top: 1px solid var(--border); padding-top: 0.75rem; flex-wrap: wrap;">
                      <div class="flex gap-1 flex-wrap">
                        ${Auth.hasPermission('faculty.profile') ? `
                          <button class="btn btn-primary btn-sm view-faculty-profile" data-id="${f.facultyId}" title="View Faculty Profile & Assigned Students">
                            <i class="fas fa-id-badge"></i> Profile (${Auth.hasPermission('faculty.assigned_students.view') ? summary.totalCount : 'View'})
                          </button>
                        ` : ''}
                        ${Auth.hasPermission('faculty.docs.download') || Auth.hasPermission('faculty.docs.upload') ? `
                          <button class="btn btn-secondary btn-sm manage-faculty-docs" data-id="${f.facultyId}">
                            <i class="fas fa-file-invoice"></i> Docs (${f.documents ? f.documents.length : 0})
                          </button>
                        ` : ''}
                        ${Auth.hasPermission('faculty.edit') ? `
                          <button class="btn btn-secondary btn-sm manage-faculty-assignments" data-id="${f.facultyId}" title="Map Assigned Students">
                            <i class="fas fa-user-graduate"></i> Map
                          </button>
                        ` : ''}
                      </div>
                      ${Auth.hasPermission('faculty.edit') || Auth.hasPermission('faculty.delete') ? `
                        <div class="flex gap-1">
                          ${Auth.hasPermission('faculty.edit') ? `<button class="btn btn-secondary btn-sm edit-faculty-btn" data-id="${f.facultyId}"><i class="fas fa-edit"></i></button>` : ''}
                          ${Auth.hasPermission('faculty.delete') ? `<button class="btn btn-danger btn-sm delete-faculty-btn" data-id="${f.facultyId}"><i class="fas fa-trash"></i></button>` : ''}
                        </div>
                      ` : ''}
                    </div>
                  </div>
                `;
                }).join('')}
              </div>
              ${renderPaginationBar()}
            `;
          }
        } else {
          // Table Mode
          tableBtn.classList.remove('btn-secondary');
          tableBtn.classList.add('btn-primary');
          gridBtn.classList.remove('btn-primary');
          gridBtn.classList.add('btn-secondary');

          if (pagedList.length === 0) {
            container.innerHTML = `
              <div class="table-container">
                <table class="data-table">
                  <thead>
                    <tr>
                      <th>Sr.</th>
                      <th>SU Code</th>
                      <th>Name of the Faculty</th>
                      <th>Type</th>
                      <th>Designation</th>
                      <th>Qualification</th>
                      <th>Specialization</th>
                      <th class="text-right">Total Students</th>
                      <th>Contact No.</th>
                      <th>Email</th>
                      <th>Date of Joining</th>
                      <th class="text-right">Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr><td colspan="12" class="text-center text-muted">No faculty profiles found.</td></tr>
                  </tbody>
                </table>
              </div>
            `;
          } else {
            container.innerHTML = `
              <div class="table-container">
                <table class="data-table">
                  <thead>
                    <tr>
                      <th>Sr.</th>
                      <th>SU Code</th>
                      <th>Name of the Faculty</th>
                      <th>Type</th>
                      <th>Designation</th>
                      <th>Qualification</th>
                      <th>Specialization</th>
                      <th class="text-right">Total Students</th>
                      <th>Contact No.</th>
                      <th>Email</th>
                      <th>Date of Joining</th>
                      <th class="text-right">Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    ${pagedList.map((f, idx) => {
                      const summary = getSummaryFor(f);
                      const seqNum = f.seniorityOrder || (startIndex + idx + 1);
                      return `
                      <tr>
                        <td><span class="badge badge-secondary" style="font-family: monospace;">#${seqNum}</span></td>
                        <td class="font-bold">${f.facultyId}</td>
                        <td>
                          <div class="flex align-center gap-2">
                            ${f.photo ? `
                              <img src="${f.photo}" alt="${f.name}" style="width: 32px; height: 32px; border-radius: 50%; object-fit: cover;">
                            ` : `
                              <div class="user-avatar" style="width: 32px; height: 32px; font-size: 0.8rem; border-radius: 50%; background-color: var(--primary-light); color: var(--primary);">${f.name.split(' ').map(n=>n[0]).join('').toUpperCase()}</div>
                            `}
                            <span>${f.name}</span>
                          </div>
                        </td>
                        <td><span class="badge badge-success" style="font-size:0.75rem;">${f.faculty_type || 'CSE'}</span></td>
                        <td><span class="badge badge-info" style="font-size:0.75rem;">${f.designation}</span></td>
                        <td>${f.qualification || '-'}</td>
                        <td>${f.specialization || '-'}</td>
                        <td class="text-right">
                          ${Auth.hasPermission('faculty.profile') ? `
                            <button type="button" class="badge badge-primary view-faculty-profile" data-id="${f.facultyId}" style="border:none; cursor:pointer; font-size:0.8rem;" title="Click to view students under ${escHtml(f.name)}">
                              ${Auth.hasPermission('faculty.assigned_students.view') ? summary.totalCount : 'Profile'}
                            </button>
                          ` : `<span class="badge badge-primary" style="font-size:0.8rem;">${Auth.hasPermission('faculty.assigned_students.view') ? summary.totalCount : '-'}</span>`}
                        </td>
                        <td>${f.mobile || '-'}</td>
                        <td style="font-size: 0.8rem;">${f.email || '-'}</td>
                        <td>${f.joiningDate || '-'}</td>
                        <td>
                          <div class="flex justify-end gap-1">
                            ${Auth.hasPermission('faculty.profile') ? `
                              <button class="btn btn-primary btn-sm view-faculty-profile" data-id="${f.facultyId}" title="View Faculty Profile & Students">
                                <i class="fas fa-id-badge"></i> Profile
                              </button>
                            ` : ''}
                            ${Auth.hasPermission('faculty.docs.download') || Auth.hasPermission('faculty.docs.upload') ? `
                              <button class="btn btn-secondary btn-sm manage-faculty-docs" data-id="${f.facultyId}">
                                <i class="fas fa-file-invoice"></i> Docs (${f.documents ? f.documents.length : 0})
                              </button>
                            ` : ''}
                            ${Auth.hasPermission('faculty.edit') ? `
                              <button class="btn btn-secondary btn-sm manage-faculty-assignments" data-id="${f.facultyId}" title="Map Assigned Students">
                                <i class="fas fa-user-graduate"></i> Map
                              </button>
                              <button class="btn btn-secondary btn-sm edit-faculty-btn" data-id="${f.facultyId}"><i class="fas fa-edit"></i></button>
                            ` : ''}
                            ${Auth.hasPermission('faculty.delete') ? `
                              <button class="btn btn-danger btn-sm delete-faculty-btn" data-id="${f.facultyId}"><i class="fas fa-trash-alt"></i></button>
                            ` : ''}
                          </div>
                        </td>
                      </tr>
                    `;
                    }).join('')}
                  </tbody>
                </table>
              </div>
              ${renderPaginationBar()}
            `;
          }
        }

        const pageSizeSelect = document.getElementById('faculty-page-size-select');
        if (pageSizeSelect) {
          pageSizeSelect.onchange = () => {
            pageSize = parseInt(pageSizeSelect.value, 10);
            if (isNaN(pageSize) || pageSize < 0) pageSize = 20;
            localStorage.setItem('vault_faculty_page_size', String(pageSize));
            currentPage = 1;
            renderFacultyList(orderedList);
          };
        }
        const prevBtn = document.getElementById('faculty-prev-page-btn');
        if (prevBtn) {
          prevBtn.onclick = () => {
            if (currentPage > 1) {
              currentPage--;
              renderFacultyList(orderedList);
            }
          };
        }
        const nextBtn = document.getElementById('faculty-next-page-btn');
        if (nextBtn) {
          nextBtn.onclick = () => {
            if (currentPage < totalPages) {
              currentPage++;
              renderFacultyList(orderedList);
            }
          };
        }

        bindActions();
      };

      const applyFilters = (resetPage = false) => {
        if (resetPage) currentPage = 1;
        const query = searchInput ? searchInput.value.toLowerCase().trim() : '';
        const typeVal = typeFilterSelect ? typeFilterSelect.value : '';

        const filtered = allFaculty.filter(f => {
          const matchesSearch = f.name.toLowerCase().includes(query) || 
                               f.facultyId.toLowerCase().includes(query) || 
                               (f.specialization && f.specialization.toLowerCase().includes(query)) || 
                               f.designation.toLowerCase().includes(query);
          const matchesType = !typeVal || f.faculty_type === typeVal;
          return matchesSearch && matchesType;
        });

        renderFacultyList(filtered);
      };

      // Load faculty, students, and explicit mapping data in parallel in strict uploaded Excel seniority order
      (async () => {
        const [loadedFaculty, loadedStudents, loadedAssignments] = await Promise.all([
          VaultDB.getAll('faculty'),
          VaultDB.getAll('students').catch(() => []),
          VaultDB.getFacultyStudentAssignments().catch(() => [])
        ]);

        fullFacultyPool = sortFacultyBySeniority(loadedFaculty);
        allStudents = loadedStudents;
        allAssignments = loadedAssignments;

        if (session?.role === 'faculty') {
          allFaculty = fullFacultyPool.filter(fac => doesFacultyMatchSession(fac, session, allAssignments));
        } else {
          allFaculty = fullFacultyPool;
        }

        recomputeSummaries();

        for (const fac of allFaculty) {
          if (fac.photo && VaultStorage.isStorageRef(fac.photo)) {
            fac.photo = await VaultStorage.getSignedUrl(fac.photo).catch(() => '');
          }
        }

        allFaculty = sortFacultyBySeniority(allFaculty);
        applyFilters(false);
      })();

      // Search handling
      if (searchInput) {
        searchInput.addEventListener('input', () => applyFilters(true));
      }

      // Filter handling
      if (typeFilterSelect) {
        typeFilterSelect.addEventListener('change', () => applyFilters(true));
      }

      // View Mode triggers
      if (gridBtn) {
        gridBtn.onclick = () => {
          currentMode = 'grid';
          localStorage.setItem('vault_faculty_view_mode', 'grid');
          applyFilters(false);
        };
      }
      if (tableBtn) {
        tableBtn.onclick = () => {
          currentMode = 'table';
          localStorage.setItem('vault_faculty_view_mode', 'table');
          applyFilters(false);
        };
      }

      // Bind Excel Import Modal
      const importExcelBtn = document.getElementById('import-excel-btn');
      if (importExcelBtn) {
        importExcelBtn.onclick = () => {
          this.openExcelImportModal('faculty', appController);
        };
      }

      // Bind Excel Export (filtered records)
      const exportExcelBtn = document.getElementById('export-excel-btn');
      if (exportExcelBtn) {
        exportExcelBtn.onclick = async () => {
          try {
            appController.showToast('Generating export...', 'info');
            const query = searchInput ? searchInput.value.toLowerCase().trim() : '';
            const typeVal = typeFilterSelect ? typeFilterSelect.value : '';

            const filteredData = allFaculty.filter(f => {
              const matchesSearch = f.name.toLowerCase().includes(query) || 
                                   f.facultyId.toLowerCase().includes(query) || 
                                   (f.specialization && f.specialization.toLowerCase().includes(query)) || 
                                   f.designation.toLowerCase().includes(query);
              const matchesType = !typeVal || f.faculty_type === typeVal;
              return matchesSearch && matchesType;
            });

            await ExcelEngine.exportData(sortFacultyBySeniority(filteredData), 'faculty', 'Faculty_Members_Export');
            await VaultDB.addLog(session.username, session.name, 'EXCEL_EXPORT_FACULTY', `Exported ${filteredData.length} filtered faculty records.`);
            appController.showToast('Export downloaded successfully.', 'success');
          } catch (err) {
            appController.showToast(err.message, 'danger');
          }
        };
      }

      // Add Faculty Modal
      const addFacultyBtn = document.getElementById('add-faculty-btn');
      if (addFacultyBtn) {
        addFacultyBtn.onclick = () => {
          const bodyHtml = `
            <form id="create-faculty-form">
              <div class="form-group">
                <label class="form-label">Faculty ID (Required)</label>
                <input type="text" id="fac-id" class="form-control" placeholder="e.g. FAC093" style="padding-left: 1rem;" required autocomplete="off">
              </div>
              <div class="form-group">
                <label class="form-label">Full Name</label>
                <input type="text" id="fac-name" class="form-control" placeholder="Dr. Raj Kumar" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Faculty Type</label>
                <select id="fac-type" class="form-control" style="padding-left: 1rem;" required>
                  <option value="CSE">CSE</option>
                  <option value="Mathematics">Mathematics</option>
                </select>
              </div>
              <div class="form-group">
                <label class="form-label">Designation</label>
                <input type="text" id="fac-des" class="form-control" placeholder="e.g. Associate Professor" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Qualification</label>
                <input type="text" id="fac-qual" class="form-control" placeholder="Ph.D. in Computer Science" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Specialization Area</label>
                <input type="text" id="fac-spec" class="form-control" placeholder="e.g. Machine Learning, NLP" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Email Address</label>
                <input type="email" id="fac-email" class="form-control" placeholder="raj.kumar@shooliniuniversity.com" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Mobile Number</label>
                <input type="text" id="fac-mobile" class="form-control" placeholder="9876543210" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Office Details (Room No.)</label>
                <input type="text" id="fac-office" class="form-control" placeholder="e.g. block C, Room 304" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Joining Date</label>
                <input type="date" id="fac-join" class="form-control" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Seniority Position (Optional — leave blank to append at end)</label>
                <input type="number" id="fac-seniority" class="form-control" min="1" placeholder="Auto-append at end (#${(fullFacultyPool.reduce((m, x) => Math.max(m, parsePositiveSeniorityOrder(x.seniorityOrder) || 0), 0)) + 1})" style="padding-left: 1rem;">
              </div>
              <div class="form-group">
                <label class="form-label">Profile Photo (Image - Optional)</label>
                <input type="file" id="fac-photo" class="form-control" style="padding-left: 1rem;" accept="image/*">
              </div>
              <div class="flex justify-end gap-2" style="margin-top: 1.5rem;">
                <button type="button" class="btn btn-secondary" id="cancel-create-fac">Cancel</button>
                <button type="submit" class="btn btn-primary">Create Profile</button>
              </div>
            </form>
          `;
          openModal('Add Faculty Member', bodyHtml);
          document.getElementById('cancel-create-fac').onclick = closeModal;

          document.getElementById('create-faculty-form').onsubmit = async (e) => {
            e.preventDefault();
            const facultyId = document.getElementById('fac-id').value.trim();
            const name = document.getElementById('fac-name').value.trim();
            const designation = document.getElementById('fac-des').value.trim();
            const qualification = document.getElementById('fac-qual').value.trim();
            const specialization = document.getElementById('fac-spec').value.trim();
            const email = document.getElementById('fac-email').value.trim();
            const mobile = document.getElementById('fac-mobile').value.trim();
            const officeDetails = document.getElementById('fac-office').value.trim();
            const joiningDate = document.getElementById('fac-join').value;
            const faculty_type = document.getElementById('fac-type').value;

            try {
              const existing = await VaultDB.get('faculty', facultyId);
              if (existing) {
                appController.showToast('Faculty ID already exists.', 'danger');
                return;
              }

              const customSeniorityOrder = parsePositiveSeniorityOrder(document.getElementById('fac-seniority')?.value);
              const newFac = {
                facultyId, name, designation, qualification, specialization,
                email, mobile, officeDetails, joiningDate, photo: '', documents: [],
                faculty_type,
                ...(customSeniorityOrder !== null ? { seniorityOrder: customSeniorityOrder } : {})
              };

              const photoFile = document.getElementById('fac-photo').files[0];
              if (photoFile) {
                newFac.photo = await readFileAsBase64(photoFile);
              }

              await VaultDB.put('faculty', newFac);
              await VaultDB.addLog(session.username, session.name, 'CREATE_FACULTY_MEMBER', `Created Faculty: ${name} (${facultyId})`);
              
              appController.showToast('Faculty profile created.', 'success');
              closeModal();
              appController.navigateTo('faculty');
            } catch (err) {
              appController.showToast(err.message, 'danger');
            }
          };
        };
      }
    }

    if (viewName === 'staff') {
      const container = document.getElementById('staff-view-container');
      const searchInput = document.getElementById('staff-search-input');
      const countLabel = document.getElementById('staff-count-label');
      const gridBtn = document.getElementById('view-mode-grid-btn');
      const tableBtn = document.getElementById('view-mode-table-btn');

      let currentMode = localStorage.getItem('vault_staff_view_mode') || 'grid';
      let allStaff = [];

      const bindActions = () => {
        if (!container) return;

        // Edit Staff
        container.querySelectorAll('.edit-staff-btn').forEach(btn => {
          btn.onclick = async () => {
            const staffId = btn.getAttribute('data-id');
            const s = await VaultDB.get('staff', staffId);

            const bodyHtml = `
              <form id="edit-staff-form">
                <div class="form-group">
                  <label class="form-label">SU Code (Read-only)</label>
                  <input type="text" class="form-control" value="${s.staffId}" disabled style="padding-left: 1rem;">
                </div>
                <div class="form-group">
                  <label class="form-label">Name</label>
                  <input type="text" id="edit-stf-name" class="form-control" value="${s.name}" style="padding-left: 1rem;" required>
                </div>
                <div class="form-group">
                  <label class="form-label">Designation</label>
                  <input type="text" id="edit-stf-des" class="form-control" value="${s.designation}" style="padding-left: 1rem;" required>
                </div>
                <div class="form-group">
                  <label class="form-label">Contact Number</label>
                  <input type="text" id="edit-stf-mobile" class="form-control" value="${s.mobile || ''}" style="padding-left: 1rem;">
                </div>
                <div class="form-group">
                  <label class="form-label">Date of Joining</label>
                  <input type="date" id="edit-stf-join" class="form-control" value="${s.joiningDate || ''}" style="padding-left: 1rem;">
                </div>
                <div class="flex justify-end gap-2" style="margin-top: 1.5rem;">
                  <button type="button" class="btn btn-secondary" id="cancel-edit-stf">Cancel</button>
                  <button type="submit" class="btn btn-primary">Save Changes</button>
                </div>
              </form>
            `;

            openModal(`Edit Staff Profile: ${s.name}`, bodyHtml);
            document.getElementById('cancel-edit-stf').onclick = closeModal;

            document.getElementById('edit-staff-form').onsubmit = async (e) => {
              e.preventDefault();
              try {
                const updated = {
                  ...s,
                  name: document.getElementById('edit-stf-name').value.trim(),
                  designation: document.getElementById('edit-stf-des').value.trim(),
                  mobile: document.getElementById('edit-stf-mobile').value.trim(),
                  joiningDate: document.getElementById('edit-stf-join').value
                };

                await VaultDB.put('staff', updated);
                await VaultDB.addLog(session.username, session.name, 'EDIT_STAFF_MEMBER', `Modified Staff: ${updated.name} (${staffId})`);
                
                appController.showToast('Staff profile updated.', 'success');
                closeModal();
                appController.navigateTo('staff');
              } catch (err) {
                appController.showToast(err.message, 'danger');
              }
            };
          };
        });

        // Delete Staff
        container.querySelectorAll('.delete-staff-btn').forEach(btn => {
          btn.onclick = async () => {
            const staffId = btn.getAttribute('data-id');
            if (confirm(`Permanently delete staff profile ${staffId}?`)) {
              await VaultDB.delete('staff', staffId);
              await VaultDB.addLog(session.username, session.name, 'DELETE_STAFF', `Deleted Staff ID: ${staffId}`);
              appController.showToast('Staff deleted successfully.', 'success');
              appController.navigateTo('staff');
            }
          };
        });

        // Manage Staff Documents
        container.querySelectorAll('.manage-staff-docs').forEach(btn => {
          btn.onclick = async () => {
            const staffId = btn.getAttribute('data-id');
            const s = await VaultDB.get('staff', staffId);
            const canUploadStaffDocs = Auth.hasPermission('staff.edit') || Auth.hasPermission('vault.upload');
            const canDeleteStaffDocs = Auth.hasPermission('staff.edit') || Auth.hasPermission('vault.delete');
            const canPrintStaffDocs = Auth.hasPermission('vault.print');
            const canDownloadStaffDocs = Auth.hasPermission('vault.download');

            const docs = s.documents || [];

            const bodyHtml = `
              <div class="flex-column gap-3">
                ${canUploadStaffDocs ? `
                  <form id="upload-staff-doc-form">
                    <h4 style="margin-bottom:1rem; border-bottom:1px solid var(--border); padding-bottom:0.25rem;">Upload Document</h4>
                    <div class="form-group">
                      <label class="form-label">Document Display Name</label>
                      <input type="text" id="stf-doc-name" class="form-control" placeholder="e.g. CV, Contract" style="padding-left:1rem;" required>
                    </div>
                    <div class="form-group">
                      <label class="form-label">Select File</label>
                      <input type="file" id="stf-doc-file" class="form-control" style="padding-left:1rem;" required>
                    </div>
                    <button type="submit" class="btn btn-primary btn-sm"><i class="fas fa-upload"></i> Upload</button>
                  </form>
                ` : ''}

                <h4 style="margin: 1rem 0 0.5rem 0; border-bottom:1px solid var(--border); padding-bottom:0.25rem;">Staff Document Portfolio</h4>
                <div class="table-container">
                  <table class="data-table" style="font-size:0.85rem;">
                    <thead>
                      <tr>
                        <th>Document Name</th>
                        <th>Date Uploaded</th>
                        <th>Action</th>
                      </tr>
                    </thead>
                    <tbody>
                      ${docs.length === 0 ? `
                        <tr><td colspan="3" class="text-center text-muted">No documents uploaded.</td></tr>
                      ` : docs.map(d => `
                        <tr>
                          <td class="font-semibold">${d.name}</td>
                          <td>${new Date(d.date).toLocaleDateString()}</td>
                          <td>
                            <div class="flex gap-1 align-center">
                              <button class="btn btn-secondary btn-sm" onclick="window.viewDocument('${d.file.replace(/'/g, "\\'")}', '${d.name.replace(/'/g, "\\'")}')" title="Show"><i class="fas fa-eye"></i></button>
                              ${canPrintStaffDocs ? `<button class="btn btn-secondary btn-sm" onclick="window.printDocument('${d.file.replace(/'/g, "\\'")}', '${d.name.replace(/'/g, "\\'")}')" title="Print"><i class="fas fa-print"></i></button>` : ''}
                              ${canDownloadStaffDocs ? `<button class="btn btn-secondary btn-sm" onclick="window.downloadDocument('${d.file.replace(/'/g, "\\'")}', '${d.name.replace(/'/g, "\\'")}')" title="Download"><i class="fas fa-download"></i></button>` : ''}
                              ${canDeleteStaffDocs ? `<button class="btn btn-danger btn-sm delete-stf-doc" data-id="${d.id}" style="margin-left: 0.5rem;"><i class="fas fa-trash-alt"></i></button>` : ''}
                            </div>
                          </td>
                        </tr>
                      `).join('')}
                    </tbody>
                  </table>
                </div>
              </div>
            `;

            openModal(`Staff Credentials Portfolio: ${s.name}`, bodyHtml);

            const uploadForm = document.getElementById('upload-staff-doc-form');
            if (uploadForm) {
              uploadForm.onsubmit = async (e) => {
                e.preventDefault();
                const name = document.getElementById('stf-doc-name').value.trim();
                const fileInput = document.getElementById('stf-doc-file');
                if (fileInput.files.length === 0) return;

                try {
                  const base64 = await readFileAsBase64(fileInput.files[0]);
                  const nextDocs = s.documents || [];
                  nextDocs.push({
                    id: Date.now(),
                    name,
                    date: new Date().toISOString(),
                    file: base64
                  });

                  s.documents = nextDocs;
                  await VaultDB.put('staff', s);
                  await VaultDB.addLog(session.username, session.name, 'UPLOAD_STAFF_DOC', `Uploaded document ${name} for Staff: ${s.name}`);
                  
                  appController.showToast('Document uploaded successfully.', 'success');
                  closeModal();
                  appController.navigateTo('staff');
                } catch (err) {
                  appController.showToast(err.message, 'danger');
                }
              };
            }

            container.querySelectorAll('.delete-stf-doc').forEach(dBtn => {
              dBtn.onclick = async () => {
                const docId = parseInt(dBtn.getAttribute('data-id'));
                if (confirm('Delete document portfolio item?')) {
                  s.documents = s.documents.filter(d => d.id !== docId);
                  await VaultDB.put('staff', s);
                  await VaultDB.addLog(session.username, session.name, 'DELETE_STAFF_DOC', `Deleted document portfolio item from Staff: ${s.name}`);
                  appController.showToast('Document deleted.', 'success');
                  closeModal();
                  appController.navigateTo('staff');
                }
              };
            });
          };
        });
      };

      const renderStaffList = (filteredList) => {
        if (countLabel) {
          countLabel.innerText = `Showing ${filteredList.length} staff members`;
        }

        if (currentMode === 'grid') {
          gridBtn.classList.remove('btn-secondary');
          gridBtn.classList.add('btn-primary');
          tableBtn.classList.remove('btn-primary');
          tableBtn.classList.add('btn-secondary');

          if (filteredList.length === 0) {
            container.innerHTML = `<div class="panel text-center text-muted" style="width: 100%;">No staff profiles created yet.</div>`;
          } else {
            container.innerHTML = `
              <div class="user-grid">
                ${filteredList.map(s => `
                  <div class="user-card animate-fade-in">
                    <div class="flex align-center gap-3">
                      <div class="user-avatar" style="width: 60px; height: 60px; font-size: 1.5rem; border-radius: 50%; background-color: var(--secondary-hover); color: white;">${s.name.split(' ').map(n=>n[0]).join('').toUpperCase()}</div>
                      <div>
                        <h4 class="font-bold" style="font-size: 1.05rem;">${s.name}</h4>
                        <span class="badge badge-info" style="font-size: 0.7rem; padding: 0.15rem 0.5rem; margin-top: 0.25rem;">${s.designation}</span>
                      </div>
                    </div>
                    <div class="flex-column gap-1" style="font-size: 0.85rem; margin-top: 0.5rem; border-top: 1px dashed var(--border); padding-top: 0.75rem;">
                      <div><strong>SU Code:</strong> ${s.staffId}</div>
                      <div><strong>Contact:</strong> ${s.mobile || '-'}</div>
                      <div><strong>Joining Date:</strong> ${s.joiningDate || '-'}</div>
                    </div>
                    <div class="flex justify-between align-center" style="margin-top: auto; border-top: 1px solid var(--border); padding-top: 0.75rem;">
                      ${Auth.hasPermission('staff.profile') || Auth.hasPermission('vault.view') || Auth.hasPermission('vault.download') || Auth.hasPermission('vault.upload') ? `
                        <button class="btn btn-secondary btn-sm manage-staff-docs" data-id="${s.staffId}">
                          <i class="fas fa-file-invoice"></i> Docs (${s.documents ? s.documents.length : 0})
                        </button>
                      ` : '<span></span>'}
                      ${Auth.hasPermission('staff.edit') || Auth.hasPermission('staff.delete') ? `
                        <div class="flex gap-1">
                          ${Auth.hasPermission('staff.edit') ? `<button class="btn btn-secondary btn-sm edit-staff-btn" data-id="${s.staffId}"><i class="fas fa-edit"></i></button>` : ''}
                          ${Auth.hasPermission('staff.delete') ? `<button class="btn btn-danger btn-sm delete-staff-btn" data-id="${s.staffId}"><i class="fas fa-trash"></i></button>` : ''}
                        </div>
                      ` : ''}
                    </div>
                  </div>
                `).join('')}
              </div>
            `;
          }
        } else {
          // Table Mode
          tableBtn.classList.remove('btn-secondary');
          tableBtn.classList.add('btn-primary');
          gridBtn.classList.remove('btn-primary');
          gridBtn.classList.add('btn-secondary');

          if (filteredList.length === 0) {
            container.innerHTML = `
              <div class="table-container">
                <table class="data-table">
                  <thead>
                    <tr>
                      <th>Sr. No.</th>
                      <th>Name</th>
                      <th>Designation</th>
                      <th>SU Code</th>
                      <th>Contact</th>
                      <th>Date of Joining</th>
                      <th class="text-right">Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr><td colspan="7" class="text-center text-muted">No staff profiles found.</td></tr>
                  </tbody>
                </table>
              </div>
            `;
          } else {
            container.innerHTML = `
              <div class="table-container">
                <table class="data-table">
                  <thead>
                    <tr>
                      <th>Sr. No.</th>
                      <th>Name</th>
                      <th>Designation</th>
                      <th>SU Code</th>
                      <th>Contact</th>
                      <th>Date of Joining</th>
                      <th class="text-right">Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    ${filteredList.map((s, idx) => `
                      <tr>
                        <td>${s.srNo || idx + 1}</td>
                        <td>
                          <div class="flex align-center gap-2">
                            <div class="user-avatar" style="width: 32px; height: 32px; font-size: 0.8rem; border-radius: 50%; background-color: var(--secondary-hover); color: white;">${s.name.split(' ').map(n=>n[0]).join('').toUpperCase()}</div>
                            <span>${s.name}</span>
                          </div>
                        </td>
                        <td><span class="badge badge-info" style="font-size:0.75rem;">${s.designation}</span></td>
                        <td class="font-bold">${s.staffId}</td>
                        <td>${s.mobile || '-'}</td>
                        <td>${s.joiningDate || '-'}</td>
                        <td>
                          <div class="flex justify-end gap-1">
                            ${Auth.hasPermission('staff.profile') || Auth.hasPermission('vault.view') || Auth.hasPermission('vault.download') || Auth.hasPermission('vault.upload') ? `
                              <button class="btn btn-secondary btn-sm manage-staff-docs" data-id="${s.staffId}">
                                <i class="fas fa-file-invoice"></i> Docs (${s.documents ? s.documents.length : 0})
                              </button>
                            ` : ''}
                            ${Auth.hasPermission('staff.edit') ? `
                              <button class="btn btn-secondary btn-sm edit-staff-btn" data-id="${s.staffId}"><i class="fas fa-edit"></i></button>
                            ` : ''}
                            ${Auth.hasPermission('staff.delete') ? `
                              <button class="btn btn-danger btn-sm delete-staff-btn" data-id="${s.staffId}"><i class="fas fa-trash-alt"></i></button>
                            ` : ''}
                          </div>
                        </td>
                      </tr>
                    `).join('')}
                  </tbody>
                </table>
              </div>
            `;
          }
        }

        bindActions();
      };

      // Load data and initial render
      (async () => {
        allStaff = await VaultDB.getAll('staff');
        renderStaffList(allStaff);
      })();

      // Search handling
      if (searchInput) {
        searchInput.addEventListener('input', () => {
          const query = searchInput.value.toLowerCase().trim();
          const filtered = allStaff.filter(s => {
            return s.name.toLowerCase().includes(query) || s.staffId.toLowerCase().includes(query) || s.designation.toLowerCase().includes(query);
          });
          renderStaffList(filtered);
        });
      }

      // View Mode triggers
      if (gridBtn) {
        gridBtn.onclick = () => {
          currentMode = 'grid';
          localStorage.setItem('vault_staff_view_mode', 'grid');
          const query = searchInput ? searchInput.value.toLowerCase().trim() : '';
          const filtered = allStaff.filter(s => {
            return s.name.toLowerCase().includes(query) || s.staffId.toLowerCase().includes(query) || s.designation.toLowerCase().includes(query);
          });
          renderStaffList(filtered);
        };
      }
      if (tableBtn) {
        tableBtn.onclick = () => {
          currentMode = 'table';
          localStorage.setItem('vault_staff_view_mode', 'table');
          const query = searchInput ? searchInput.value.toLowerCase().trim() : '';
          const filtered = allStaff.filter(s => {
            return s.name.toLowerCase().includes(query) || s.staffId.toLowerCase().includes(query) || s.designation.toLowerCase().includes(query);
          });
          renderStaffList(filtered);
        };
      }

      // Bind Excel Import Modal
      const importExcelBtn = document.getElementById('import-excel-btn');
      if (importExcelBtn) {
        importExcelBtn.onclick = () => {
          this.openExcelImportModal('staff', appController);
        };
      }

      // Bind Excel Export (filtered records)
      const exportExcelBtn = document.getElementById('export-excel-btn');
      if (exportExcelBtn) {
        exportExcelBtn.onclick = async () => {
          try {
            appController.showToast('Generating export...', 'info');
            const query = searchInput ? searchInput.value.toLowerCase().trim() : '';
            const filteredData = allStaff.filter(s => {
              return s.name.toLowerCase().includes(query) || s.staffId.toLowerCase().includes(query) || s.designation.toLowerCase().includes(query);
            });

            await ExcelEngine.exportData(filteredData, 'staff', 'Staff_Directory_Export');
            await VaultDB.addLog(session.username, session.name, 'EXCEL_EXPORT_STAFF', `Exported ${filteredData.length} filtered staff records.`);
            appController.showToast('Export downloaded successfully.', 'success');
          } catch (err) {
            appController.showToast(err.message, 'danger');
          }
        };
      }

      // Add Staff Modal
      const addStaffBtn = document.getElementById('add-staff-btn');
      if (addStaffBtn) {
        addStaffBtn.onclick = () => {
          const bodyHtml = `
            <form id="create-staff-form">
              <div class="form-group">
                <label class="form-label">SU Code (Required)</label>
                <input type="text" id="stf-id" class="form-control" placeholder="e.g. SU251" style="padding-left: 1rem;" required autocomplete="off">
              </div>
              <div class="form-group">
                <label class="form-label">Name</label>
                <input type="text" id="stf-name" class="form-control" placeholder="Er. Raj Kumar" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Designation</label>
                <input type="text" id="stf-des" class="form-control" placeholder="e.g. Lab Technician, Office Assistant" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Contact Number</label>
                <input type="text" id="stf-mobile" class="form-control" placeholder="98164-81695" style="padding-left: 1rem;">
              </div>
              <div class="form-group">
                <label class="form-label">Date of Joining</label>
                <input type="date" id="stf-join" class="form-control" style="padding-left: 1rem;">
              </div>
              <div class="flex justify-end gap-2" style="margin-top: 1.5rem;">
                <button type="button" class="btn btn-secondary" id="cancel-create-stf">Cancel</button>
                <button type="submit" class="btn btn-primary">Create Profile</button>
              </div>
            </form>
          `;
          openModal('Add Staff Member', bodyHtml);
          document.getElementById('cancel-create-stf').onclick = closeModal;

          document.getElementById('create-staff-form').onsubmit = async (e) => {
            e.preventDefault();
            const staffId = document.getElementById('stf-id').value.trim();
            const name = document.getElementById('stf-name').value.trim();
            const designation = document.getElementById('stf-des').value.trim();
            const mobile = document.getElementById('stf-mobile').value.trim();
            const joiningDate = document.getElementById('stf-join').value;

            try {
              const existing = await VaultDB.get('staff', staffId);
              if (existing) {
                appController.showToast('SU Code already exists.', 'danger');
                return;
              }

              const newStf = {
                staffId, name, designation, mobile,
                joiningDate, srNo: '', documents: []
              };

              await VaultDB.put('staff', newStf);
              await VaultDB.addLog(session.username, session.name, 'CREATE_STAFF_MEMBER', `Created Staff: ${name} (${staffId})`);
              
              appController.showToast('Staff profile created.', 'success');
              closeModal();
              appController.navigateTo('staff');
            } catch (err) {
              appController.showToast(err.message, 'danger');
            }
          };
        };
      }

      // Edit Staff
      document.querySelectorAll('.edit-staff-btn').forEach(btn => {
        btn.onclick = async () => {
          const staffId = btn.getAttribute('data-id');
          const s = await VaultDB.get('staff', staffId);

          const bodyHtml = `
            <form id="edit-staff-form">
              <div class="form-group">
                <label class="form-label">SU Code (Read-only)</label>
                <input type="text" class="form-control" value="${s.staffId}" disabled style="padding-left: 1rem;">
              </div>
              <div class="form-group">
                <label class="form-label">Name</label>
                <input type="text" id="edit-stf-name" class="form-control" value="${s.name}" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Designation</label>
                <input type="text" id="edit-stf-des" class="form-control" value="${s.designation}" style="padding-left: 1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Contact Number</label>
                <input type="text" id="edit-stf-mobile" class="form-control" value="${s.mobile || ''}" style="padding-left: 1rem;">
              </div>
              <div class="form-group">
                <label class="form-label">Date of Joining</label>
                <input type="date" id="edit-stf-join" class="form-control" value="${s.joiningDate || ''}" style="padding-left: 1rem;">
              </div>
              <div class="flex justify-end gap-2" style="margin-top: 1.5rem;">
                <button type="button" class="btn btn-secondary" id="cancel-edit-stf">Cancel</button>
                <button type="submit" class="btn btn-primary">Save Changes</button>
              </div>
            </form>
          `;

          openModal(`Edit Staff: ${s.name}`, bodyHtml);
          document.getElementById('cancel-edit-stf').onclick = closeModal;

          document.getElementById('edit-staff-form').onsubmit = async (e) => {
            e.preventDefault();
            try {
              const updated = {
                ...s,
                name: document.getElementById('edit-stf-name').value.trim(),
                designation: document.getElementById('edit-stf-des').value.trim(),
                mobile: document.getElementById('edit-stf-mobile').value.trim(),
                joiningDate: document.getElementById('edit-stf-join').value
              };

              await VaultDB.put('staff', updated);
              await VaultDB.addLog(session.username, session.name, 'EDIT_STAFF_MEMBER', `Modified Staff: ${updated.name} (${staffId})`);
              
              appController.showToast('Staff profile updated.', 'success');
              closeModal();
              appController.navigateTo('staff');
            } catch (err) {
              appController.showToast(err.message, 'danger');
            }
          };
        };
      });

      // Delete Staff
      document.querySelectorAll('.delete-staff-btn').forEach(btn => {
        btn.onclick = async () => {
          const staffId = btn.getAttribute('data-id');
          if (confirm(`Permanently delete staff profile ${staffId}?`)) {
            await VaultDB.delete('staff', staffId);
            await VaultDB.addLog(session.username, session.name, 'DELETE_STAFF', `Deleted Staff ID: ${staffId}`);
            appController.showToast('Staff deleted successfully.', 'success');
            appController.navigateTo('staff');
          }
        };
      });

      // Manage Staff Documents Modal
      document.querySelectorAll('.manage-staff-docs').forEach(btn => {
        btn.onclick = async () => {
          const staffId = btn.getAttribute('data-id');
          const s = await VaultDB.get('staff', staffId);
          const canUploadStaffDocs = Auth.hasPermission('staff.edit') || Auth.hasPermission('vault.upload');
          const canDeleteStaffDocs = Auth.hasPermission('staff.edit') || Auth.hasPermission('vault.delete');
          const canPrintStaffDocs = Auth.hasPermission('vault.print');
          const canDownloadStaffDocs = Auth.hasPermission('vault.download');

          const docs = s.documents || [];

          const bodyHtml = `
            <div class="flex-column gap-3">
              ${canUploadStaffDocs ? `
                <form id="upload-staff-doc-form">
                  <h4 style="margin-bottom:1rem; border-bottom:1px solid var(--border); padding-bottom:0.25rem;">Upload Document</h4>
                  <div class="form-group">
                    <label class="form-label">Document Display Name</label>
                    <input type="text" id="stf-doc-name" class="form-control" placeholder="e.g. CV, Contract" style="padding-left:1rem;" required>
                  </div>
                  <div class="form-group">
                    <label class="form-label">Select File</label>
                    <input type="file" id="stf-doc-file" class="form-control" style="padding-left:1rem;" required>
                  </div>
                  <button type="submit" class="btn btn-primary btn-sm"><i class="fas fa-upload"></i> Upload</button>
                </form>
              ` : ''}

              <h4 style="margin: 1rem 0 0.5rem 0; border-bottom:1px solid var(--border); padding-bottom:0.25rem;">Staff Document Portfolio</h4>
              <div class="table-container">
                <table class="data-table" style="font-size:0.85rem;">
                  <thead>
                    <tr>
                      <th>Document Name</th>
                      <th>Date Uploaded</th>
                      <th>Action</th>
                    </tr>
                  </thead>
                  <tbody>
                    ${docs.length === 0 ? `
                      <tr><td colspan="3" class="text-center text-muted">No documents uploaded.</td></tr>
                    ` : docs.map(d => `
                      <tr>
                        <td class="font-semibold">${d.name}</td>
                        <td>${new Date(d.date).toLocaleDateString()}</td>
                        <td>
                          <div class="flex gap-1 align-center">
                             <button class="btn btn-secondary btn-sm" onclick="window.viewDocument('${d.file.replace(/'/g, "\\'")}', '${d.name.replace(/'/g, "\\'")}')" title="Show"><i class="fas fa-eye"></i></button>
                             ${canPrintStaffDocs ? `<button class="btn btn-secondary btn-sm" onclick="window.printDocument('${d.file.replace(/'/g, "\\'")}', '${d.name.replace(/'/g, "\\'")}')" title="Print"><i class="fas fa-print"></i></button>` : ''}
                             ${canDownloadStaffDocs ? `<button class="btn btn-secondary btn-sm" onclick="window.downloadDocument('${d.file.replace(/'/g, "\\'")}', '${d.name.replace(/'/g, "\\'")}')" title="Download"><i class="fas fa-download"></i></button>` : ''}
                             ${canDeleteStaffDocs ? `<button class="btn btn-danger btn-sm delete-stf-doc" data-id="${d.id}" style="margin-left: 0.5rem;"><i class="fas fa-trash-alt"></i></button>` : ''}
                           </div>
                        </td>
                      </tr>
                    `).join('')}
                  </tbody>
                </table>
              </div>
            </div>
          `;

          openModal(`Staff Credentials Portfolio: ${s.name}`, bodyHtml);

          const uploadForm = document.getElementById('upload-staff-doc-form');
          if (uploadForm) {
            uploadForm.onsubmit = async (e) => {
              e.preventDefault();
              const name = document.getElementById('stf-doc-name').value.trim();
              const fileInput = document.getElementById('stf-doc-file');
              if (fileInput.files.length === 0) return;

              try {
                const base64 = await readFileAsBase64(fileInput.files[0]);
                const nextDocs = s.documents || [];
                nextDocs.push({
                  id: Date.now(),
                  name,
                  date: new Date().toISOString(),
                  file: base64
                });

                s.documents = nextDocs;
                await VaultDB.put('staff', s);
                await VaultDB.addLog(session.username, session.name, 'UPLOAD_STAFF_DOC', `Uploaded document ${name} for Staff: ${s.name}`);
                
                appController.showToast('Document uploaded successfully.', 'success');
                closeModal();
                appController.navigateTo('staff');
              } catch (err) {
                appController.showToast(err.message, 'danger');
              }
            };
          }

          document.querySelectorAll('.delete-stf-doc').forEach(dBtn => {
            dBtn.onclick = async () => {
              const docId = parseInt(dBtn.getAttribute('data-id'));
              if (confirm('Delete document portfolio item?')) {
                const target = s.documents.find(d => d.id === docId);
                if (target && target.file) await VaultStorage.deleteFile(target.file);
                s.documents = s.documents.filter(d => d.id !== docId);
                await VaultDB.put('staff', s);
                await VaultDB.addLog(session.username, session.name, 'DELETE_STAFF_DOC', `Deleted document portfolio item from Staff: ${s.name}`);
                appController.showToast('Document deleted.', 'success');
                closeModal();
                appController.navigateTo('staff');
              }
            };
          });
        };
      });
    }

    if (viewName === 'documents') {
      const searchInput = document.getElementById('doc-search-input');
      const tabs = document.querySelectorAll('.category-tab-btn');

      tabs.forEach(tab => {
        tab.onclick = () => {
          const cat = tab.getAttribute('data-cat');
          appController.activeDocCategory = cat;
          appController.navigateTo('documents');
        };
      });

      if (searchInput) {
        searchInput.oninput = () => {
          const filter = searchInput.value.toLowerCase().trim();
          const rows = document.querySelectorAll('#docs-table-body tr');
          let count = 0;

          rows.forEach(row => {
            if (row.cells.length <= 1) return;
            const text = row.innerText.toLowerCase();
            if (text.includes(filter)) {
              row.classList.remove('d-none');
              count++;
            } else {
              row.classList.add('d-none');
            }
          });

          const label = document.getElementById('doc-count-label');
          if (label) label.innerText = `Showing ${count} files`;
        };
      }

      const uploadBtn = document.getElementById('upload-dept-doc-btn');
      if (uploadBtn) {
        uploadBtn.onclick = () => {
          const bodyHtml = `
            <form id="upload-dept-file-form">
              <div class="form-group">
                <label class="form-label">Document Title / Display Name</label>
                <input type="text" id="dept-doc-name" class="form-control" placeholder="e.g. Circular regarding exam prep" style="padding-left:1rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Category</label>
                <select id="dept-doc-cat" class="form-control" style="padding-left:1rem;">
                  <option value="Circulars">Circulars</option>
                  <option value="Office Orders">Office Orders</option>
                  <option value="Notices">Notices</option>
                  <option value="Official Letters">Official Letters</option>
                  <option value="Others">Others</option>
                </select>
              </div>
              <div class="form-group">
                <label class="form-label">Short Description</label>
                <textarea id="dept-doc-desc" class="form-control" placeholder="Brief outline of document contents..." style="padding-left:1rem; min-height:80px;"></textarea>
              </div>
              <div class="form-group">
                <label class="form-label">Select File</label>
                <input type="file" id="dept-doc-file" class="form-control" style="padding-left:1rem;" required>
              </div>
              <div class="flex justify-end gap-2" style="margin-top: 1.5rem;">
                <button type="button" class="btn btn-secondary" id="cancel-upload-dept-doc">Cancel</button>
                <button type="submit" class="btn btn-primary">Archive File</button>
              </div>
            </form>
          `;
          openModal('Upload Department Record File', bodyHtml);
          document.getElementById('cancel-upload-dept-doc').onclick = closeModal;

          document.getElementById('upload-dept-file-form').onsubmit = async (e) => {
            e.preventDefault();
            const fileInput = document.getElementById('dept-doc-file');
            if (fileInput.files.length === 0) return;

            try {
              const file = fileInput.files[0];
              const base64 = await readFileAsBase64(file);

              const name = document.getElementById('dept-doc-name').value.trim();
              const category = document.getElementById('dept-doc-cat').value;
              const description = document.getElementById('dept-doc-desc').value.trim();

              const docObj = {
                docId: `GEN_DEPT_${Date.now()}`,
                name,
                category,
                description,
                uploadedBy: session.name,
                uploadDate: new Date().toISOString(),
                fileBase64: base64
              };

              await VaultDB.put('documents', docObj);
              await VaultDB.addLog(session.username, session.name, 'UPLOAD_DEPT_RECORD', `Archived department document ${name} in repository category: ${category}`);
              
              appController.showToast('Document archived successfully.', 'success');
              closeModal();
              appController.navigateTo('documents');
            } catch (err) {
              appController.showToast(err.message, 'danger');
            }
          };
        };
      }

      document.querySelectorAll('.preview-dept-doc-btn').forEach(pBtn => {
        pBtn.onclick = async () => {
          const docId = pBtn.getAttribute('data-id');
          const doc = await VaultDB.get('documents', docId);
          if (doc && (doc.fileBase64 || doc.storagePath)) {
            const ref = doc.fileBase64 || `sb://${doc.bucketName || 'ysaicds-vault-documents'}/${doc.storagePath}`;
            await window.viewDocument(ref, doc.name);
          } else {
            appController.showToast('Document file content not found.', 'warning');
          }
        };
      });

      document.querySelectorAll('.delete-dept-doc-btn').forEach(dBtn => {
        dBtn.onclick = async () => {
          const docId = dBtn.getAttribute('data-id');
          if (confirm('Permanently delete document from department archive?')) {
            await VaultDB.delete('documents', docId);
            await VaultDB.addLog(session.username, session.name, 'DELETE_DEPT_RECORD', `Deleted department document: ${docId}`);
            appController.showToast('Document deleted.', 'success');
            appController.navigateTo('documents');
          }
        };
      });
    }

    if (viewName === 'templates') {
      this.bindTemplatesEvents(appController, session);
    }

    if (viewName === 'templates_detail') {
      this.bindTemplatesDetailEvents(appController, session);
    }

    if (viewName === 'global_search') {
      document.querySelectorAll('.quick-search-navigate').forEach(btn => {
        btn.onclick = () => {
          const view = btn.getAttribute('data-view');
          const id = btn.getAttribute('data-id');
          
          if (view === 'phd_profile_detail') {
            appController.selectedPhdRegNo = id;
            appController.activePhdTab = 'profile';
          }
          appController.navigateTo(view);
        };
      });
    }

    if (viewName === 'admin_backups') {
      const exportBtn = document.getElementById('trigger-export-btn');
      const restoreBtn = document.getElementById('trigger-restore-btn');
      const fileInput = document.getElementById('restore-file-input');
      const seedResetBtn = document.getElementById('trigger-seed-reset-btn');

      if (exportBtn) {
        exportBtn.onclick = async () => {
          try {
            appController.showToast('Exporting database schema...', 'info');
            const dataStr = await VaultDB.exportBackup();
            
            const blob = new Blob([dataStr], { type: 'application/json' });
            const url = URL.createObjectURL(blob);
            
            const link = document.createElement('a');
            link.href = url;
            link.download = `YsaicdsVaultBackup_${new Date().toISOString().split('T')[0]}.json`;
            link.click();
            URL.revokeObjectURL(url);

            await VaultDB.addLog(session.username, session.name, 'EXPORT_BACKUP', 'Successfully exported database JSON backup.');
            appController.showToast('Backup JSON downloaded successfully.', 'success');
            appController.navigateTo('admin_backups');
          } catch (err) {
            appController.showToast(err.message, 'danger');
          }
        };
      }

      if (restoreBtn) {
        restoreBtn.onclick = () => {
          if (!Auth.hasPermission('admin.settings.modify')) {
            appController.showToast('Access Denied: Modify System Settings permission required.', 'danger');
            return;
          }
          const file = fileInput.files[0];
          if (!file) {
            appController.showToast('Please select a valid JSON backup file first.', 'warning');
            return;
          }

          if (confirm('Warning: This will overwrite ALL current database entries, files, and users. Do you wish to continue?')) {
            const reader = new FileReader();
            reader.onload = async (evt) => {
              try {
                const data = evt.target.result;
                JSON.parse(data);
                
                await VaultDB.importBackup(data);
                appController.showToast('Database restore successfully completed. Refreshing page...', 'success');
                setTimeout(() => window.location.reload(), 1500);
              } catch (err) {
                appController.showToast(`Restore failed: Invalid JSON schema format.`, 'danger');
              }
            };
            reader.readAsText(file);
          }
        };
      }

      if (seedResetBtn) {
        seedResetBtn.onclick = async () => {
          if (!Auth.hasPermission('admin.settings.modify')) {
            appController.showToast('Access Denied: Modify System Settings permission required.', 'danger');
            return;
          }
          if (confirm('Warning: This will clear the entire database and restore the default seeded lists for PhD Scholars, UG/PG Students, Faculty, and Staff. All custom modifications will be lost. Do you wish to continue?')) {
            try {
              appController.showToast('Restoring default seeded lists...', 'info');
              await VaultDB.resetToDefaultSeed();
              appController.showToast('Seeded database lists restored successfully. Reloading...', 'success');
              setTimeout(() => window.location.reload(), 1500);
            } catch (err) {
              appController.showToast(`Restore failed: ${err.message}`, 'danger');
            }
          }
        };
      }

      // Gemini AI Auto-Extraction Settings Listeners
      const geminiInput = document.getElementById('gemini-api-key-input');
      const saveGeminiBtn = document.getElementById('save-gemini-key-btn');
      const clearGeminiBtn = document.getElementById('clear-gemini-key-btn');
      const geminiStatus = document.getElementById('gemini-key-status');

      if (geminiInput && geminiStatus) {
        const storedKey = localStorage.getItem('gemini_api_key') || '';
        if (storedKey) {
          geminiInput.value = storedKey;
          geminiStatus.innerText = '✅ Gemini AI Active: API Key is saved locally in your browser.';
          geminiStatus.style.color = 'var(--success)';
        } else {
          geminiStatus.innerText = '⚠️ Gemini AI Inactive: Add an API key to enable high-precision AI document scanning.';
          geminiStatus.style.color = 'var(--warning)';
        }

        if (saveGeminiBtn) {
          saveGeminiBtn.onclick = () => {
            if (!Auth.hasPermission('admin.settings.modify')) {
              appController.showToast('Access Denied: Modify System Settings permission required.', 'danger');
              return;
            }
            const val = geminiInput.value.trim();
            if (!val) {
              appController.showToast('Please enter a valid API key.', 'warning');
              return;
            }
            localStorage.setItem('gemini_api_key', val);
            geminiStatus.innerText = '✅ Gemini AI Active: API Key is saved locally in your browser.';
            geminiStatus.style.color = 'var(--success)';
            appController.showToast('Gemini API key saved successfully.', 'success');
          };
        }

        if (clearGeminiBtn) {
          clearGeminiBtn.onclick = () => {
            if (!Auth.hasPermission('admin.settings.modify')) {
              appController.showToast('Access Denied: Modify System Settings permission required.', 'danger');
              return;
            }
            localStorage.removeItem('gemini_api_key');
            geminiInput.value = '';
            geminiStatus.innerText = '⚠️ Gemini AI Inactive: Add an API key to enable high-precision AI document scanning.';
            geminiStatus.style.color = 'var(--warning)';
            appController.showToast('Gemini API key cleared.', 'info');
          };
        }
      }
    }

    if (viewName === 'admin_users') {
      bindUserManagementEvents(appController, UI).catch(err => {
        appController.showToast(err?.message || 'Unable to initialize user management controls.', 'danger');
      });
    }

    if (viewName === 'admin_logs') {
      const searchInput = document.getElementById('log-search-input');
      if (searchInput) {
        searchInput.oninput = async () => {
          const query = searchInput.value.toLowerCase().trim();
          const logs = await VaultDB.getAll('activity_logs');
          logs.sort((a, b) => new Date(b.timestamp) - new Date(a.timestamp));

          const filtered = logs.filter(l => {
            return l.userName.toLowerCase().includes(query) || 
                   (l.userRole && l.userRole.toLowerCase().includes(query)) || 
                   l.action.toLowerCase().includes(query) || 
                   l.details.toLowerCase().includes(query);
          });

          const tbody = document.getElementById('log-table-tbody');
          if (tbody) {
            tbody.innerHTML = filtered.length === 0 ? `
              <tr><td colspan="4" class="text-center text-muted">No matching logs found.</td></tr>
            ` : filtered.map(l => `
              <tr>
                <td class="log-time" style="white-space: nowrap;">${new Date(l.timestamp).toLocaleString()}</td>
                <td>
                  <div class="font-semibold">${l.userName}</div>
                  <div class="text-muted" style="font-size: 0.75rem;">${l.userRole || '-'}</div>
                </td>
                <td>
                  <span class="badge badge-secondary" style="font-family: monospace;">${l.action}</span>
                </td>
                <td style="white-space: normal; max-width: 400px; word-break: break-all;">${l.details}</td>
              </tr>
            `).join('');
          }
        };
      }
    }
  }

  // Automation: Generate and Print official NOC document using dynamic HTML template print layout
  static printNocDocument(student) {
    const printWindow = window.open('', '_blank', 'width=800,height=900');
    if (!printWindow) {
      alert('Pop-up blocker is preventing document generation. Please enable pop-ups and try again.');
      return;
    }

    const templateHtml = `
      <!DOCTYPE html>
      <html>
      <head>
        <title>NOC Certificate - ${student.regNo}</title>
        <style>
          @import url('https://fonts.googleapis.com/css2?family=Outfit:wght@400;500;600;700&display=swap');
          body {
            font-family: 'Outfit', sans-serif;
            padding: 3rem;
            color: #111827;
            line-height: 1.6;
            background-color: white;
          }
          .letterhead {
            text-align: center;
            border-bottom: 3px double #1e3a8a;
            padding-bottom: 1.5rem;
            margin-bottom: 3rem;
          }
          .university-name {
            font-size: 1.8rem;
            font-weight: 800;
            color: #1e3a8a;
            letter-spacing: 0.02em;
          }
          .school-name {
            font-size: 1.1rem;
            font-weight: 600;
            color: #d97706;
            margin-top: 0.25rem;
            text-transform: uppercase;
          }
          .address {
            font-size: 0.85rem;
            color: #6b7280;
            margin-top: 0.25rem;
          }
          .doc-title {
            text-align: center;
            font-size: 1.4rem;
            font-weight: 700;
            margin-bottom: 3rem;
            text-decoration: underline;
            color: #1e3a8a;
          }
          .meta-info {
            display: flex;
            justify-content: space-between;
            margin-bottom: 2rem;
            font-size: 0.95rem;
          }
          .body-content {
            text-align: justify;
            margin-bottom: 4rem;
            font-size: 1.1rem;
          }
          .footer-signs {
            display: flex;
            justify-content: space-between;
            margin-top: 5rem;
          }
          .sign-block {
            text-align: center;
            width: 200px;
          }
          .sign-line {
            border-top: 1px solid #111827;
            margin-bottom: 0.5rem;
          }
          @media print {
            body { padding: 1.5rem; }
            button { display: none; }
          }
          .no-print-bar {
            background-color: #f3f4f6;
            padding: 0.75rem 1.5rem;
            display: flex;
            justify-content: flex-end;
            margin-bottom: 2rem;
            border-radius: 8px;
            border: 1px solid #e5e7eb;
          }
          .print-btn {
            background-color: #1e3a8a;
            color: white;
            border: none;
            padding: 0.5rem 1rem;
            font-weight: bold;
            border-radius: 4px;
            cursor: pointer;
          }
        </style>
      </head>
      <body>
        <div class="no-print-bar">
          <button class="print-btn" onclick="window.print()">Print Document / Save PDF</button>
        </div>
        
        <div class="letterhead">
          <div class="university-name">SHOOLINI UNIVERSITY</div>
          <div class="school-name">Yogananda School of AI, Computer & Data Sciences</div>
          <div class="address">Post Box No. 9, Solan Oachghat Kumarhatti Highway, Solan, Himachal Pradesh 173229</div>
        </div>

        <div class="meta-info">
          <div><strong>Ref No:</strong> ${student.nocNumber}</div>
          <div><strong>Date:</strong> ${new Date(student.nocIssueDate).toLocaleDateString(undefined, { year: 'numeric', month: 'long', day: 'numeric' })}</div>
        </div>

        <div class="doc-title">NO OBJECTION CERTIFICATE</div>

        <div class="body-content">
          This is to certify that <strong>Mr./Ms. ${student.name}</strong>, bearing registration number <strong>${student.regNo}</strong>${student.rollNo ? `, roll number <strong>${student.rollNo}</strong>` : ''}, is a bona-fide student of the <strong>${student.programme}</strong> programme (Batch: <strong>${student.batch}</strong>), Semester <strong>${student.semester}</strong> at the Yogananda School of AI, Computer and Data Sciences, Shoolini University.
          <br><br>
          The department has <strong>No Objection</strong> to his/her participation in <strong>${student.nocPurpose}</strong>.
          <br><br>
          We wish him/her academic success in all future endeavors.
        </div>

        <div class="footer-signs">
          <div class="sign-block">
            <div class="sign-line"></div>
            <strong>Prepared By</strong>
            <div style="font-size: 0.85rem; color: #4b5563;">Department Coordinator</div>
          </div>
          <div class="sign-block">
            <div class="sign-line"></div>
            <strong>Head of Department</strong>
            <div style="font-size: 0.85rem; color: #4b5563;">YSAICDS</div>
          </div>
        </div>
      </body>
      </html>
    `;

    printWindow.document.write(templateHtml);
    printWindow.document.close();
  }

  // Generate dynamic HTML preview for the predefined template categories
  static getFormattedTemplateContent(category, scholar, refNo, dateString) {
    const formattedDate = dateString ? new Date(dateString).toLocaleDateString('en-GB', { day: 'numeric', month: 'long', year: 'numeric' }) : new Date().toLocaleDateString('en-GB', { day: 'numeric', month: 'long', year: 'numeric' });
    const name = scholar ? scholar.name : '[SCHOLAR NAME]';
    const regNo = scholar ? scholar.regNo : '[REGISTRATION NO]';
    const specialization = scholar ? (scholar.specialization || scholar.researchArea || 'Not specified') : '[SPECIALIZATION]';
    const supervisor = scholar ? scholar.supervisor || 'Not assigned' : '[RESEARCH SUPERVISOR]';
    const coSupervisor = scholar ? scholar.coSupervisor || 'None' : '[CO-SUPERVISOR]';
    const course = scholar ? scholar.course || 'PhD' : '[COURSE]';

    let content = '';
    let title = '';

    switch (category) {
      case 'bonafide':
        title = 'BONAFIDE CERTIFICATE';
        content = `
          <p style="text-align: justify; line-height: 1.8; margin-top: 2rem;">
            This is to certify that Mr./Ms. <strong>${name}</strong>, Registration No. <strong>${regNo}</strong> is a bonafide research scholar of the <strong>Yogananda School of AI, Computer and Data Sciences</strong>, Shoolini University.
          </p>
          <p style="text-align: justify; line-height: 1.8;">
            He/She is pursuing his/her <strong>${course}</strong> program in the specialization of <strong>"${specialization}"</strong> under the supervision of <strong>${supervisor}</strong>${coSupervisor && coSupervisor !== 'None' ? ` and co-supervision of <strong>${coSupervisor}</strong>` : ''}.
          </p>
          <p style="text-align: justify; line-height: 1.8;">
            To the best of our knowledge, his/her character and conduct have been exemplary during his/her tenure at the School. This certificate is being issued upon the request of the scholar for academic/official registration purposes.
          </p>
        `;
        break;

      case 'character':
        title = 'CHARACTER CERTIFICATE';
        content = `
          <p style="text-align: justify; line-height: 1.8; margin-top: 2rem;">
            This is to certify that Mr./Ms. <strong>${name}</strong>, Registration No. <strong>${regNo}</strong> has been a student of this school. During his/her research tenure in <strong>${course}</strong>, he/she has conducted research under the guidance of <strong>${supervisor}</strong>.
          </p>
          <p style="text-align: justify; line-height: 1.8;">
            He/She bears a good moral character and, to the best of my knowledge, has not participated in any activities detrimental to the discipline of the university. His/Her conduct during this period has been highly satisfactory.
          </p>
          <p style="text-align: justify; line-height: 1.8;">
            I wish him/her all success in his/her future endeavors.
          </p>
        `;
        break;

      case 'equivalence':
        title = 'EQUIVALENCE CERTIFICATE';
        content = `
          <p style="text-align: justify; line-height: 1.8; margin-top: 2rem;">
            This is to certify that the coursework curriculum completed by Mr./Ms. <strong>${name}</strong>, Registration No. <strong>${regNo}</strong>, under the program <strong>${course}</strong>, is hereby evaluated and declared equivalent to the national standards defined under UGC (Minimum Standards and Procedure for Award of Ph.D. Degree) Regulations.
          </p>
          <p style="text-align: justify; line-height: 1.8;">
            The scholar completed his/her coursework with a research methodology component and subject-specific courses under the direction of the Departmental Academic Committee.
          </p>
        `;
        break;

      case 'guide_allotment':
        title = 'SUPERVISOR ALLOTMENT LETTER';
        content = `
          <p style="text-align: justify; line-height: 1.8; margin-top: 2rem;">
            As approved by the Departmental Research Committee (DRC) and RGC, Mr./Ms. <strong>${name}</strong>, Registration No. <strong>${regNo}</strong>, who has been registered for the <strong>${course}</strong> program, is officially allotted the following research supervisors:
          </p>
          <div style="margin: 1.5rem 0; padding-left: 2rem; line-height: 1.8;">
            1. <strong>Supervisor:</strong> ${supervisor}<br>
            ${coSupervisor && coSupervisor !== 'None' ? `2. <strong>Co-Supervisor:</strong> ${coSupervisor}<br>` : ''}
            3. <strong>Discipline/Specialization:</strong> ${course} / ${specialization}
          </div>
          <p style="text-align: justify; line-height: 1.8;">
            The supervisor(s) are requested to guide the candidate in forming the Research Guiding Committee (RGC) and submitting the synopsis proposal within the prescribed timeline.
          </p>
        `;
        break;

      case 'lor':
        title = 'LETTER OF RECOMMENDATION';
        content = `
          <p style="text-align: justify; line-height: 1.8; margin-top: 2rem;">
            It is a pleasure to write this letter of recommendation for Mr./Ms. <strong>${name}</strong>, who has been a PhD scholar in my research group under the program <strong>${course}</strong> since his/her enrollment.
          </p>
          <p style="text-align: justify; line-height: 1.8;">
            I have known the candidate closely as his/her supervisor. His/Her specialization is <strong>"${specialization}"</strong>, where he/she has demonstrated outstanding analytical skills, creativity, and commitment to scientific inquiry. He/She has published peer-reviewed academic works and has a strong foundation in core machine learning and algorithms.
          </p>
          <p style="text-align: justify; line-height: 1.8;">
            I recommend him/her with high confidence for any advanced research positions, fellowships, or academic opportunities.
          </p>
        `;
        break;

      case 'noc':
        title = 'NO OBJECTION CERTIFICATE';
        content = `
          <p style="text-align: justify; line-height: 1.8; margin-top: 2rem;">
            This is to certify that Mr./Ms. <strong>${name}</strong>, Registration No. <strong>${regNo}</strong>, is a registered PhD scholar in the <strong>${course}</strong> program at the Yogananda School of AI, Computer and Data Sciences.
          </p>
          <p style="text-align: justify; line-height: 1.8;">
            The School has no objection to the candidate participating in internships, collaborating on external research, or accessing data sets at other institutions as part of his/her research thesis works.
          </p>
          <p style="text-align: justify; line-height: 1.8;">
            The supervisors have confirmed that his/her coursework requirements are completed and this work will not affect his/her thesis timeline.
          </p>
        `;
        break;

      case 'synopsis_notice':
        title = 'NOTICE: SUBMISSION OF PHD SYNOPSIS';
        content = `
          <p style="text-align: justify; line-height: 1.8; margin-top: 2rem;">
            This is to inform all faculty members and research scholars that Mr./Ms. <strong>${name}</strong>, Registration No. <strong>${regNo}</strong>, has submitted the draft copy of his/her PhD synopsis proposal in the specialization of <strong>"${specialization}"</strong> under the supervision of <strong>${supervisor}</strong>.
          </p>
          <p style="text-align: justify; line-height: 1.8;">
            The draft copy of the synopsis is available in the School library / department office for inspection and feedback. Any academic suggestions or comments may be forwarded in writing to the Dean's Office within 15 days of this notice.
          </p>
        `;
        break;

      case 'synopsis_viva':
        title = 'NOTICE: PHD SYNOPSIS VIVA-VOCE EXAM';
        content = `
          <p style="text-align: justify; line-height: 1.8; margin-top: 2rem;">
            This is to notify that the PhD Synopsis Viva-Voce examination of research scholar Mr./Ms. <strong>${name}</strong>, Registration No. <strong>${regNo}</strong>, will be conducted as per the details below:
          </p>
          <div style="margin: 1.5rem 0; padding-left: 2rem; line-height: 1.8; background-color: var(--background); padding: 1rem; border-radius: var(--radius-sm);">
            <strong>Specialization / Topic:</strong> "${specialization}"<br>
            <strong>Supervisor:</strong> ${supervisor}<br>
            <strong>Date & Time:</strong> [Enter Date & Time]<br>
            <strong>Mode / Venue:</strong> Seminars Hall / Online Link [Enter Venue]
          </div>
          <p style="text-align: justify; line-height: 1.8;">
            All members of the RGC, faculty, and interested research scholars are cordially invited to attend the synopsis presentation.
          </p>
        `;
        break;

      case 'thesis_notice':
        title = 'NOTICE: SUBMISSION OF PHD THESIS';
        content = `
          <p style="text-align: justify; line-height: 1.8; margin-top: 2rem;">
            This is to inform all DRC committee members and faculty that Mr./Ms. <strong>${name}</strong>, Registration No. <strong>${regNo}</strong>, has submitted the draft copy of his/her PhD research thesis in the specialization of <strong>"${specialization}"</strong> under the supervision of <strong>${supervisor}</strong>.
          </p>
          <p style="text-align: justify; line-height: 1.8;">
            The thesis draft has been audited for plagiarism and is available in the School office for reference. Feedback and recommendations may be sent to the Dean's Office prior to scheduling the final defense examination.
          </p>
        `;
        break;

      case 'thesis_viva':
        title = 'NOTICE: PHD THESIS VIVA-VOCE DEFENSE';
        content = `
          <p style="text-align: justify; line-height: 1.8; margin-top: 2rem;">
            This is to notify that the Final PhD Thesis Viva-Voce defense of research scholar Mr./Ms. <strong>${name}</strong>, Registration No. <strong>${regNo}</strong>, will be conducted as per the details below:
          </p>
          <div style="margin: 1.5rem 0; padding-left: 2rem; line-height: 1.8; background-color: var(--background); padding: 1rem; border-radius: var(--radius-sm);">
            <strong>Specialization / Topic:</strong> "${specialization}"<br>
            <strong>Supervisor:</strong> ${supervisor}<br>
            <strong>External Examiner:</strong> [Enter Examiner Name]<br>
            <strong>Date & Time:</strong> [Enter Date & Time]<br>
            <strong>Venue:</strong> Conference Room / Online Link
          </div>
          <p style="text-align: justify; line-height: 1.8;">
            All RGC committee members, faculty, and research candidates are requested to attend.
          </p>
        `;
        break;

      case 'dept_notice':
        title = 'DEPARTMENTAL NOTICE';
        content = `
          <p style="text-align: justify; line-height: 1.8; margin-top: 2rem;">
            This notice is issued to doctoral candidate Mr./Ms. <strong>${name}</strong>, Registration No. <strong>${regNo}</strong>.
          </p>
          <p style="text-align: justify; line-height: 1.8;">
            You are hereby requested to submit your semi-annual progress report and RGC recommendations for the current semester to the department office on or before the due date. Failure to submit within the timeline may result in a delay in registration renewal.
          </p>
        `;
        break;

      case 'thesis_forwarding':
        title = 'THESIS FORWARDING LETTER';
        content = `
          <p style="text-align: justify; line-height: 1.8; margin-top: 2rem;">
            To,<br>
            <strong>The Controller of Examinations,</strong><br>
            Shoolini University, Solan, HP.
          </p>
          <p style="text-align: justify; line-height: 1.8;">
            Subject: Forwarding of Ph.D. Thesis of Mr./Ms. <strong>${name}</strong>
          </p>
          <p style="text-align: justify; line-height: 1.8;">
            Sir/Madam,<br>
            The PhD thesis titled <strong>"${area}"</strong> prepared by Mr./Ms. <strong>${name}</strong>, Registration No. <strong>${regNo}</strong>, under my supervision is hereby forwarded for evaluation.
          </p>
          <p style="text-align: justify; line-height: 1.8;">
            All coursework requirements, plagiarism audits, and synopsis publications have been verified and found complete.
          </p>
        `;
        break;

      case 'synopsis_forwarding':
        title = 'SYNOPSIS FORWARDING LETTER';
        content = `
          <p style="text-align: justify; line-height: 1.8; margin-top: 2rem;">
            To,<br>
            <strong>The Dean Academics / DRC Chair,</strong><br>
            Shoolini University.
          </p>
          <p style="text-align: justify; line-height: 1.8;">
            Subject: Forwarding of PhD Research Synopsis Proposal
          </p>
          <p style="text-align: justify; line-height: 1.8;">
            Sir/Madam,<br>
            The research synopsis proposal of Mr./Ms. <strong>${name}</strong>, Registration No. <strong>${regNo}</strong>, under the course <strong>${course}</strong> is forwarded herewith. The synopsis has been reviewed and approved by the RAC committee members.
          </p>
        `;
        break;

      default:
        title = 'CERTIFICATE';
        content = '<p>Official Department Document template format content.</p>';
    }

    return `
      <div style="font-family: 'Outfit', 'Inter', sans-serif; max-width: 650px; margin: 0 auto; color: #1f2937; background-color: #ffffff; padding: 2rem; border: 1px solid #e5e7eb; border-radius: 4px; box-sizing: border-box;">
        
        <!-- Document Header / Letterhead -->
        <div style="text-align: center; border-bottom: 2px double #1f2937; padding-bottom: 1rem; margin-bottom: 1.5rem;">
          <h2 style="font-size: 1.25rem; font-weight: 800; margin: 0; letter-spacing: 0.5px; color: #1e3a8a; text-transform: uppercase;">Yogananda School of AI, Computer and Data Sciences</h2>
          <div style="font-size: 0.75rem; color: #4b5563; margin-top: 0.25rem; font-weight: 500;">SHOOLINI UNIVERSITY OF BIOTECHNOLOGY AND MANAGEMENT SCIENCES</div>
          <div style="font-size: 0.7rem; color: #6b7280; margin-top: 0.1rem;">Solan, Himachal Pradesh, India - 173229 | Email: dean.ysaicds@shooliniuniversity.com</div>
        </div>

        <!-- Meta References Info -->
        <div style="display: flex; justify-content: space-between; font-size: 0.85rem; margin-bottom: 2rem;">
          <div><strong>Ref:</strong> ${refNo}</div>
          <div><strong>Date:</strong> ${formattedDate}</div>
        </div>

        <!-- Document Title -->
        <div style="text-align: center; font-size: 1.1rem; font-weight: 800; text-decoration: underline; margin-bottom: 2rem; text-transform: uppercase; color: #111827;">
          ${title}
        </div>

        <!-- Dynamic Letter Body -->
        <div style="font-size: 0.95rem; text-align: justify;" contenteditable="true" id="generated-doc-body-editable">
          ${content}
        </div>

        <!-- Official Signatures Block -->
        <div style="display: flex; justify-content: space-between; margin-top: 4rem; font-size: 0.85rem; padding: 0 1rem;">
          <div style="text-align: center; width: 180px;">
            <div style="border-top: 1px solid #9ca3af; margin-bottom: 0.4rem; padding-top: 0.25rem;"></div>
            <strong>Research Supervisor</strong>
            <div style="font-size: 0.75rem; color: #4b5563;">YSAICDS</div>
          </div>
          <div style="text-align: center; width: 180px;">
            <div style="border-top: 1px solid #9ca3af; margin-bottom: 0.4rem; padding-top: 0.25rem;"></div>
            <strong>Dean / Head of School</strong>
            <div style="font-size: 0.75rem; color: #4b5563;">YSAICDS, Shoolini University</div>
          </div>
        </div>
      </div>
    `;
  }

  static openModal(title, bodyHtml) {
    const modal = document.getElementById('app-modal');
    if (modal) {
      document.getElementById('modal-title-text').innerText = title;
      document.getElementById('modal-body-content').innerHTML = bodyHtml;
      modal.classList.remove('d-none');
      modal.classList.add('active');
    }
  }

  static closeModal() {
    const modal = document.getElementById('app-modal');
    if (modal) modal.classList.remove('active');
  }

  static readFileAsBase64(file) {
    return new Promise((resolve, reject) => {
      const reader = new FileReader();
      reader.onload = () => resolve(reader.result);
      reader.onerror = (e) => reject(e);
      reader.readAsDataURL(file);
    });
  }

  static async bindTemplatesEvents(appController, session) {
    const container = document.getElementById('templates-view-container');
    const searchInput = document.getElementById('template-search-input');
    const filterCategory = document.getElementById('filter-template-category');
    const gridBtn = document.getElementById('template-view-grid-btn');
    const tableBtn = document.getElementById('template-view-table-btn');
    const countLabel = document.getElementById('templates-count-label');

    let currentMode = localStorage.getItem('vault_templates_view_mode') || 'grid';
    let allTemplates = [];

    const CATEGORY_NAMES = {
      bonafide: 'Bonafide Certificate',
      character: 'Character Certificate',
      equivalence: 'Equivalence Certificate',
      guide_allotment: 'Guide Allotment Letter',
      lor: 'Letter of Recommendation (LOR)',
      noc: 'No Objection Certificate (NOC)',
      synopsis_notice: 'PhD Synopsis Notice',
      synopsis_viva: 'PhD Synopsis Viva Notice',
      thesis_notice: 'PhD Thesis Notice',
      thesis_viva: 'PhD Thesis Viva Notice',
      dept_notice: 'Departmental Notice',
      synopsis_forwarding: 'Synopsis Forwarding Letter',
      thesis_forwarding: 'Thesis Forwarding Letter'
    };

    const openVersionHistoryModal = async (templateId) => {
      const t = await VaultDB.get('templates', templateId);
      if (!t) return;

      const bodyHtml = `
        <div class="flex-column gap-3">
          <div style="background-color: var(--background); padding: 1rem; border-radius: var(--radius-sm); border: 1px solid var(--border);">
            <strong>Template Name:</strong> ${t.name}<br>
            <strong>Category:</strong> ${CATEGORY_NAMES[t.category] || t.category}<br>
            <strong>Current Version:</strong> v${t.currentVersion}
          </div>

          <h4 class="font-bold" style="font-size: 0.95rem; margin-top: 0.5rem; border-bottom: 1px solid var(--border); padding-bottom: 0.25rem;">Upload New Version</h4>
          <form id="upload-new-version-form">
            <div class="form-group">
              <label class="form-label">Version Label</label>
              <input type="text" id="new-version-label" class="form-control" placeholder="e.g. 1.1" style="padding-left:1rem;" required>
            </div>
            <div class="form-group">
              <label class="form-label">Change Notes</label>
              <input type="text" id="new-version-notes" class="form-control" placeholder="Update layout margins..." style="padding-left:1rem;" required>
            </div>
            <div class="form-group">
              <label class="form-label">Select Template File (DOCX/PDF/EXCEL)</label>
              <input type="file" id="new-version-file" class="form-control" accept=".docx,.pdf,.xlsx,.xls" required>
            </div>
            <button type="submit" class="btn btn-primary" style="width:100%; margin-top: 1rem; justify-content: center;">
              <i class="fas fa-upload"></i> Upload & Replace Current
            </button>
          </form>

          <h4 class="font-bold" style="font-size: 0.95rem; margin-top: 1rem; border-bottom: 1px solid var(--border); padding-bottom: 0.25rem;">Version History</h4>
          <div class="table-container" style="max-height: 200px; overflow-y: auto;">
            <table class="data-table" style="font-size: 0.85rem;">
              <thead>
                <tr>
                  <th>Ver</th>
                  <th>File Name</th>
                  <th>Uploaded By</th>
                  <th>Date</th>
                  <th>Action</th>
                </tr>
              </thead>
              <tbody>
                ${t.versions.map((v, idx) => `
                  <tr>
                    <td class="font-bold">v${v.version}</td>
                    <td style="white-space: normal; max-width: 150px; text-overflow: ellipsis; overflow: hidden;">${v.fileName}</td>
                    <td>${v.uploadedBy}</td>
                    <td>${v.uploadDate}</td>
                    <td>
                      <button class="btn btn-secondary btn-sm download-version-btn" data-tid="${t.templateId}" data-idx="${idx}" title="Download">
                        <i class="fas fa-download"></i>
                      </button>
                    </td>
                  </tr>
                `).reverse().join('')}
              </tbody>
            </table>
          </div>
          
          <div class="flex justify-end" style="margin-top: 1rem;">
            <button class="btn btn-secondary" onclick="closeModal()">Close</button>
          </div>
        </div>
      `;

      openModal('Template Version History', bodyHtml);

      document.querySelectorAll('.download-version-btn').forEach(btn => {
        btn.onclick = async () => {
          const tid = btn.getAttribute('data-tid');
          const idx = parseInt(btn.getAttribute('data-idx'));
          const templ = await VaultDB.get('templates', tid);
          if (templ && templ.versions[idx]) {
            const ver = templ.versions[idx];
            const link = document.createElement('a');
            link.href = ver.fileContent;
            link.download = ver.fileName;
            document.body.appendChild(link);
            link.click();
            document.body.removeChild(link);
          }
        };
      });

      document.getElementById('upload-new-version-form').onsubmit = async (e) => {
        e.preventDefault();
        const verLabel = document.getElementById('new-version-label').value.trim();
        const notes = document.getElementById('new-version-notes').value.trim();
        const fileInput = document.getElementById('new-version-file');

        if (fileInput.files.length === 0) return;
        const file = fileInput.files[0];

        try {
          appController.showToast('Reading template file...', 'info');
          const base64 = await UI.readFileAsBase64(file);

          const newVersion = {
            version: verLabel,
            fileName: file.name,
            fileContent: base64,
            uploadedBy: session.name,
            uploadDate: new Date().toLocaleDateString('en-GB'),
            changeNotes: notes
          };

          t.currentVersion = verLabel;
          t.lastUpdated = new Date().toLocaleString();
          t.uploadedBy = session.name;
          t.versions.push(newVersion);

          await VaultDB.put('templates', t);
          await VaultDB.addLog(session.username, session.name, 'UPLOAD_TEMPLATE_VERSION', `Uploaded template version v${verLabel} for ${t.name}`);
          appController.showToast('Template version uploaded successfully.', 'success');
          closeModal();
          appController.navigateTo('templates');
        } catch (err) {
          appController.showToast(err.message, 'danger');
        }
      };
    };

    const renderTemplates = (filtered) => {
      if (!container) return;

      if (countLabel) {
        countLabel.innerText = `Showing ${filtered.length} templates`;
      }

      if (currentMode === 'grid') {
        gridBtn.classList.remove('btn-secondary');
        gridBtn.classList.add('btn-primary');
        tableBtn.classList.remove('btn-primary');
        tableBtn.classList.add('btn-secondary');

        if (filtered.length === 0) {
          container.innerHTML = `<div class="panel text-center text-muted" style="width: 100%;">No document templates found.</div>`;
        } else {
          container.innerHTML = `
            <div class="dashboard-grid" style="grid-template-columns: repeat(auto-fill, minmax(320px, 1fr)); gap: 1.5rem; width: 100%;">
              ${filtered.map(t => `
                <div class="widget-card animate-fade-in flex flex-column justify-between" style="border-top: 4px solid var(--primary); padding: 1.5rem; background-color: var(--surface); border-radius: var(--radius-md); box-shadow: var(--shadow-sm); height: 100%;">
                  <div>
                    <div class="flex justify-between align-start" style="margin-bottom: 0.75rem;">
                      <span class="badge badge-info" style="font-size: 0.75rem;">
                        ${CATEGORY_NAMES[t.category] || t.category}
                      </span>
                      <span class="badge badge-secondary" style="font-family: monospace; font-size: 0.75rem;">
                        v${t.currentVersion}
                      </span>
                    </div>

                    <div style="margin-bottom: 1rem;">
                      <h4 class="font-bold" style="font-size: 1.1rem; margin: 0; color: var(--text);">${t.name}</h4>
                      <p class="text-muted" style="font-size: 0.8rem; margin: 0.25rem 0 0 0; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; height: 35px;">
                        ${t.description || 'No description provided.'}
                      </p>
                    </div>

                    <div style="font-size: 0.8rem; background-color: var(--background); padding: 0.6rem; border-radius: var(--radius-sm); border: 1px solid var(--border); margin-bottom: 1rem;">
                      <div style="margin-bottom: 0.25rem;">
                        <span class="text-muted"><i class="fas fa-university" style="width: 14px;"></i> Program:</span> 
                        <strong>${t.targetProgram ? t.targetProgram.join(', ') : 'All'}</strong>
                      </div>
                      <div>
                        <span class="text-muted"><i class="fas fa-history" style="width: 14px;"></i> Updated:</span> 
                        <strong>${t.lastUpdated || '-'}</strong>
                      </div>
                    </div>
                  </div>

                  <div class="flex gap-1 justify-end" style="border-top: 1px solid var(--border); padding-top: 0.75rem; margin-top: auto; width: 100%;">
                    <button class="btn btn-primary btn-sm download-current-template-btn" data-id="${t.templateId}" title="Download Latest Version" style="flex: 1; justify-content: center;">
                      <i class="fas fa-download"></i> Download
                    </button>
                    <button class="btn btn-secondary btn-sm template-history-btn" data-id="${t.templateId}" title="Version History">
                      <i class="fas fa-history"></i>
                    </button>
                    ${Auth.hasPermission('templates.delete') ? `
                      <button class="btn btn-danger btn-sm delete-template-btn" data-id="${t.templateId}" title="Delete Template">
                        <i class="fas fa-trash-alt"></i>
                      </button>
                    ` : ''}
                  </div>
                </div>
              `).join('')}
            </div>
          `;
        }
      } else {
        gridBtn.classList.remove('btn-primary');
        gridBtn.classList.add('btn-secondary');
        tableBtn.classList.remove('btn-secondary');
        tableBtn.classList.add('btn-primary');

        if (filtered.length === 0) {
          container.innerHTML = `<div class="panel text-center text-muted" style="width: 100%;">No document templates found.</div>`;
        } else {
          container.innerHTML = `
            <div class="table-container" style="width: 100%;">
              <table class="data-table">
                <thead>
                  <tr>
                    <th>Template Name</th>
                    <th>Category</th>
                    <th>Programs / Dept</th>
                    <th>Version</th>
                    <th>Last Updated</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  ${filtered.map(t => `
                    <tr>
                      <td>
                        <div class="font-semibold">${t.name}</div>
                        <div class="text-muted" style="font-size: 0.75rem; max-width: 250px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">${t.description || '-'}</div>
                      </td>
                      <td><span class="badge badge-info">${CATEGORY_NAMES[t.category] || t.category}</span></td>
                      <td>
                        <div style="font-size: 0.85rem;"><strong>Programs:</strong> ${t.targetProgram ? t.targetProgram.join(', ') : 'All'}</div>
                        <div style="font-size: 0.75rem;" class="text-muted"><strong>Dept:</strong> ${t.targetDept || '-'}</div>
                      </td>
                      <td style="font-family: monospace;">v${t.currentVersion}</td>
                      <td style="font-size: 0.8rem;">${t.lastUpdated || '-'}</td>
                      <td>
                        <div class="flex gap-1">
                          <button class="btn btn-primary btn-sm download-current-template-btn" data-id="${t.templateId}">
                            <i class="fas fa-download"></i>
                          </button>
                          <button class="btn btn-secondary btn-sm template-history-btn" data-id="${t.templateId}">
                            <i class="fas fa-history"></i> Logs
                          </button>
                          ${Auth.hasPermission('templates.delete') ? `
                            <button class="btn btn-danger btn-sm delete-template-btn" data-id="${t.templateId}">
                              <i class="fas fa-trash-alt"></i>
                            </button>
                          ` : ''}
                        </div>
                      </td>
                    </tr>
                  `).join('')}
                </tbody>
              </table>
            </div>
          `;
        }
      }

      container.querySelectorAll('.download-current-template-btn').forEach(btn => {
        btn.onclick = async () => {
          const tid = btn.getAttribute('data-id');
          const templ = await VaultDB.get('templates', tid);
          if (templ && templ.versions.length > 0) {
            const latest = templ.versions[templ.versions.length - 1];
            const link = document.createElement('a');
            link.href = latest.fileContent;
            link.download = latest.fileName;
            document.body.appendChild(link);
            link.click();
            document.body.removeChild(link);
          }
        };
      });

      container.querySelectorAll('.template-history-btn').forEach(btn => {
        btn.onclick = () => {
          const tid = btn.getAttribute('data-id');
          openVersionHistoryModal(tid);
        };
      });

      container.querySelectorAll('.delete-template-btn').forEach(btn => {
        btn.onclick = async () => {
          const tid = btn.getAttribute('data-id');
          if (confirm('Are you sure you want to delete this template and all its versions?')) {
            await VaultDB.delete('templates', tid);
            await VaultDB.addLog(session.username, session.name, 'DELETE_TEMPLATE', `Deleted template profile: ${tid}`);
            appController.showToast('Template deleted successfully.', 'success');
            appController.navigateTo('templates');
          }
        };
      });
    };

    const applyFilters = () => {
      const query = searchInput ? searchInput.value.toLowerCase().trim() : '';
      const category = filterCategory ? filterCategory.value : '';

      const filtered = allTemplates.filter(t => {
        const matchText = t.name.toLowerCase().includes(query) || 
                          (t.description && t.description.toLowerCase().includes(query));
        const matchCategory = !category || t.category === category;
        return matchText && matchCategory;
      });

      renderTemplates(filtered);
    };

    try {
      allTemplates = await VaultDB.getAll('templates');
      applyFilters();
    } catch (err) {
      appController.showToast(err.message, 'danger');
    }

    if (searchInput) searchInput.addEventListener('input', applyFilters);
    if (filterCategory) filterCategory.addEventListener('change', applyFilters);

    if (gridBtn) {
      gridBtn.onclick = () => {
        currentMode = 'grid';
        localStorage.setItem('vault_templates_view_mode', 'grid');
        applyFilters();
      };
    }
    if (tableBtn) {
      tableBtn.onclick = () => {
        currentMode = 'table';
        localStorage.setItem('vault_templates_view_mode', 'table');
        applyFilters();
      };
    }

    const backScholarsBtn = document.getElementById('back-to-phd-directory');
    if (backScholarsBtn) {
      backScholarsBtn.onclick = () => {
        appController.navigateTo('phd_students');
      };
    }

    const launchGenBtn = document.getElementById('launch-generator-btn');
    if (launchGenBtn) {
      launchGenBtn.onclick = () => {
        appController.navigateTo('phd_generate_doc');
      };
    }

    const uploadBtn = document.getElementById('upload-template-btn');
    if (uploadBtn) {
      uploadBtn.onclick = () => {
        const bodyHtml = `
          <form id="create-template-form">
            <div class="form-group">
              <label class="form-label">Template Profile Name</label>
              <input type="text" id="templ-name" class="form-control" placeholder="e.g. PhD Bonafide Certificate V1" style="padding-left:1rem;" required>
            </div>
            <div class="form-group">
              <label class="form-label">Predefined Category</label>
              <select id="templ-category" class="form-control" style="padding-left:1rem;" required>
                <option value="">-- Choose Category --</option>
                <option value="bonafide">Bonafide Certificate</option>
                <option value="character">Character Certificate</option>
                <option value="equivalence">Equivalence Certificate</option>
                <option value="guide_allotment">Guide Allotment Letter</option>
                <option value="lor">Letter of Recommendation (LOR)</option>
                <option value="noc">No Objection Certificate (NOC)</option>
                <option value="synopsis_notice">PhD Synopsis Notice</option>
                <option value="synopsis_viva">PhD Synopsis Viva Notice</option>
                <option value="thesis_notice">PhD Thesis Notice</option>
                <option value="thesis_viva">PhD Thesis Viva Notice</option>
                <option value="dept_notice">Departmental Notice</option>
                <option value="synopsis_forwarding">Synopsis Forwarding Letter</option>
                <option value="thesis_forwarding">Thesis Forwarding Letter</option>
              </select>
            </div>
            <div class="form-group">
              <label class="form-label">Target Programs (Check all that apply)</label>
              <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 0.5rem; background-color: var(--background); padding: 0.75rem; border-radius: var(--radius-sm); border: 1px solid var(--border);">
                <label class="flex align-center gap-2" style="font-size: 0.85rem;"><input type="checkbox" name="templ-programs" value="PhD CSE" checked> PhD CSE</label>
                <label class="flex align-center gap-2" style="font-size: 0.85rem;"><input type="checkbox" name="templ-programs" value="PhD Mathematics"> PhD Mathematics</label>
              </div>
            </div>
            <div class="form-group">
              <label class="form-label">Target Department</label>
              <input type="text" id="templ-dept" class="form-control" value="Yogananda School of AI, Computer & Data Sciences" style="padding-left:1rem;" required>
            </div>
            <div class="form-group">
              <label class="form-label">Description</label>
              <textarea id="templ-desc" class="form-control" placeholder="Official format for university registrations..." style="padding-left:1rem; min-height:60px;"></textarea>
            </div>
            <div class="form-group">
              <label class="form-label">Initial Version Label</label>
              <input type="text" id="templ-version" class="form-control" value="1.0" style="padding-left:1rem;" required>
            </div>
            <div class="form-group">
              <label class="form-label">Select Template File (DOCX/PDF/EXCEL)</label>
              <input type="file" id="templ-file" class="form-control" accept=".docx,.pdf,.xlsx,.xls" required>
            </div>
            <div class="flex justify-end gap-2" style="margin-top: 1.5rem;">
              <button type="button" class="btn btn-secondary" id="cancel-upload-templ">Cancel</button>
              <button type="submit" class="btn btn-primary">Upload & Register</button>
            </div>
          </form>
        `;

        openModal('Register New Document Template', bodyHtml);
        document.getElementById('cancel-upload-templ').onclick = closeModal;

        document.getElementById('create-template-form').onsubmit = async (e) => {
          e.preventDefault();
          const name = document.getElementById('templ-name').value.trim();
          const category = document.getElementById('templ-category').value;
          const dept = document.getElementById('templ-dept').value.trim();
          const desc = document.getElementById('templ-desc').value.trim();
          const version = document.getElementById('templ-version').value.trim();
          const fileInput = document.getElementById('templ-file');

          const checkedProgs = [];
          document.querySelectorAll('input[name="templ-programs"]:checked').forEach(cb => {
            checkedProgs.push(cb.value);
          });

          if (fileInput.files.length === 0) return;
          const file = fileInput.files[0];

          try {
            appController.showToast('Reading file data...', 'info');
            const base64 = await UI.readFileAsBase64(file);
            const templateId = `T-${Date.now()}`;

            const newVersion = {
              version,
              fileName: file.name,
              fileContent: base64,
              uploadedBy: session.name,
              uploadDate: new Date().toLocaleDateString('en-GB'),
              changeNotes: 'Initial upload.'
            };

            const newTemplate = {
              templateId,
              name,
              category,
              description: desc,
              targetProgram: checkedProgs,
              targetDept: dept,
              currentVersion: version,
              lastUpdated: new Date().toLocaleString(),
              uploadedBy: session.name,
              versions: [newVersion]
            };

            await VaultDB.put('templates', newTemplate);
            await VaultDB.addLog(session.username, session.name, 'UPLOAD_TEMPLATE', `Registered new document template format: ${name} (${category})`);
            appController.showToast('Document template registered.', 'success');
            closeModal();
            appController.navigateTo('templates');
          } catch (err) {
            appController.showToast(err.message, 'danger');
          }
        };
      };
    }
  }

  static async extractDocxPlaceholders(base64Content) {
    await UI.loadDocxLibraries();
    try {
      const resolvedData = await VaultStorage.resolveToDataUrl(base64Content);
      const pureBase64 = resolvedData.split(',')[1] || resolvedData;
      const binaryString = window.atob(pureBase64);
      const len = binaryString.length;
      const bytes = new Uint8Array(len);
      for (let i = 0; i < len; i++) {
        bytes[i] = binaryString.charCodeAt(i);
      }
      const zip = new window.PizZip(bytes.buffer);
      const docXml = zip.file("word/document.xml").asText();
      const regex = /\{\{([^}]+)\}\}/g;
      const matches = new Set();
      let match;
      while ((match = regex.exec(docXml)) !== null) {
        matches.add(match[1].trim());
      }
      return Array.from(matches);
    } catch (e) {
      console.warn("Could not scan DOCX placeholders:", e);
      return [];
    }
  }

  static async bindTemplatesEvents(appController, session) {
    const searchInput = document.getElementById('doc-type-search');
    
    if (searchInput) {
      searchInput.oninput = () => {
        const query = searchInput.value.toLowerCase().trim();
        document.querySelectorAll('.doc-type-card').forEach(card => {
          const name = card.querySelector('.doc-card-title').innerText.toLowerCase();
          if (name.includes(query)) {
            card.style.display = '';
          } else {
            card.style.display = 'none';
          }
        });
      };
    }

    document.querySelectorAll('.doc-type-card').forEach(card => {
      card.onclick = () => {
        const key = card.getAttribute('data-key');
        appController.selectedDocType = key;
        appController.navigateTo('templates_detail');
      };
    });
  }

  static async bindTemplatesDetailEvents(appController, session) {
    const docType = appController.selectedDocType || 'character';
    const templates = await VaultDB.getAll('templates');
    const typeTemplates = templates.filter(t => t.category === docType);
    
    // Tab switching
    const tabButtons = document.querySelectorAll('.tab-btn');
    const tabPanes = document.querySelectorAll('.tab-pane');
    
    tabButtons.forEach(btn => {
      btn.onclick = () => {
        tabButtons.forEach(b => {
          b.className = 'tab-btn';
          b.style.borderBottomColor = 'transparent';
          b.style.color = 'var(--text-muted)';
        });
        tabPanes.forEach(p => p.style.display = 'none');
        
        btn.className = 'tab-btn active';
        btn.style.borderBottomColor = 'var(--primary)';
        btn.style.color = 'var(--primary)';
        
        const tabId = btn.getAttribute('data-tab');
        if (tabId === 'generate') {
          document.getElementById('tab-generate').style.display = 'block';
        } else if (tabId === 'templates-manage') {
          document.getElementById('tab-templates-manage').style.display = 'block';
        } else if (tabId === 'history') {
          document.getElementById('tab-history').style.display = 'block';
        }
      };
    });

    // Single vs Batch View Switching
    const singleBtn = document.getElementById('gen-mode-single-btn');
    const batchBtn = document.getElementById('gen-mode-batch-btn');
    const singlePane = document.getElementById('pane-single-student');
    const batchPane = document.getElementById('pane-batch-generation');

    if (singleBtn && batchBtn) {
      singleBtn.onclick = () => {
        singleBtn.className = 'btn btn-primary btn-sm';
        batchBtn.className = 'btn btn-secondary btn-sm';
        if (singlePane) singlePane.style.display = 'block';
        if (batchPane) batchPane.style.display = 'none';
      };
      
      batchBtn.onclick = () => {
        batchBtn.className = 'btn btn-primary btn-sm';
        singleBtn.className = 'btn btn-secondary btn-sm';
        if (singlePane) singlePane.style.display = 'none';
        if (batchPane) batchPane.style.display = 'block';
      };
    }

    const docNames = {
      character: 'Character Certificate',
      bonafide: 'Bonafide Certificate',
      noc: 'NOC',
      recommendation_letter: 'Recommendation Letter',
      lor: 'Letter of Recommendation (LOR)',
      internship: 'Internship Certificate',
      training: 'Training Certificate',
      experience: 'Experience Certificate',
      offer_letter: 'Offer Letter',
      appointment_letter: 'Appointment Letter',
      relieving_letter: 'Relieving Letter',
      joining_letter: 'Joining Letter',
      id_card: 'Identity Card',
      fee_certificate: 'Fee Certificate',
      migration: 'Migration Certificate',
      provisional_certificate: 'Provisional Certificate',
      degree_certificate: 'Degree Certificate',
      transcript: 'Transcript',
      hall_ticket: 'Hall Ticket / Admit Card',
      synopsis_viva: 'Synopsis Viva Notice',
      thesis_viva: 'Thesis Viva Notice',
      seminar_notice: 'Seminar Notice',
      workshop_notice: 'Workshop Notice',
      meeting_notice: 'Meeting Notice',
      circular: 'Circular',
      office_order: 'Office Order',
      memorandum: 'Memorandum',
      custom_document: 'Custom Document'
    };

    // Auto Fetch vs Manual Entry Toggling
    const autoBtn = document.getElementById('entry-auto-btn');
    const manualBtn = document.getElementById('entry-manual-btn');
    const autoSelectGroup = document.getElementById('auto-fetch-select-group');
    const fieldsContainer = document.getElementById('dynamic-generation-form-fields');
    let entryMode = 'auto'; // default

    const DEFAULT_FIELDS = [
      { key: 'name', label: "Student's Name", type: 'text', placeholder: 'Full Name' },
      { key: 'fatherName', label: "Father's Name", type: 'text', placeholder: "Father's Name" },
      { key: 'motherName', label: "Mother's Name", type: 'text', placeholder: "Mother's Name" },
      { key: 'regNo', label: 'Registration No.', type: 'text', placeholder: 'Reg No.' },
      { key: 'rollNo', label: 'Roll Number', type: 'text', placeholder: 'Roll No.' },
      { key: 'programme', label: 'Program / Course', type: 'text', placeholder: 'e.g. PhD CSE' },
      { key: 'semester', label: 'Semester', type: 'text', placeholder: 'e.g. Sem 2' },
      { key: 'batch', label: 'Batch Year', type: 'text', placeholder: 'e.g. 2024' },
      { key: 'email', label: 'Email ID', type: 'email', placeholder: 'Email Address' },
      { key: 'mobile', label: 'Mobile Number', type: 'tel', placeholder: 'Mobile No.' }
    ];

    const renderFormFields = (studentData = null) => {
      if (!fieldsContainer) return;
      fieldsContainer.innerHTML = '';
      
      const drawField = (key, label, value = '') => {
        const div = document.createElement('div');
        div.className = 'form-group';
        div.style.gridColumn = ['name', 'fatherName', 'motherName', 'email', 'researchArea'].includes(key) ? 'span 2' : 'span 1';
        div.innerHTML = `
          <label class="form-label" style="font-size: 0.75rem; font-weight: 600; margin-bottom: 0.25rem;">${label} ({{${key}}})</label>
          <input type="text" class="form-control gen-field-input" data-key="${key}" value="${value}" style="font-size: 0.8rem; padding: 0.35rem 0.5rem;" required>
        `;
        fieldsContainer.appendChild(div);
      };

      // Draw active fields
      DEFAULT_FIELDS.forEach(f => {
        // Skip Roll Number/Enrollment Number for PhD scholars
        if (f.key === 'rollNo') {
          const isPhd = studentData ? (studentData.type === 'PhD') : (['synopsis_viva', 'thesis_viva', 'synopsis_notice', 'thesis_notice', 'equivalence', 'guide_allotment'].includes(docType));
          if (isPhd) return;
        }
        let val = '';
        if (studentData) {
          val = studentData[f.key] || '';
        }
        drawField(f.key, f.label, val);
      });
      
      // If student is PhD, draw PhD specific fields (supervisor, specialization)
      if (!studentData || studentData.type === 'PhD') {
        drawField('supervisor', 'Research Supervisor', studentData ? studentData.supervisor || '' : '');
        drawField('specialization', 'Specialization', studentData ? (studentData.specialization || studentData.researchArea || '') : '');
      }

      // Re-bind change listeners
      document.querySelectorAll('.gen-field-input').forEach(input => {
        input.oninput = updateLivePreview;
      });

      updateLivePreview();
    };

    if (autoBtn && manualBtn) {
      autoBtn.onclick = () => {
        entryMode = 'auto';
        autoBtn.className = 'btn btn-primary btn-sm';
        manualBtn.className = 'btn btn-secondary btn-sm';
        if (autoSelectGroup) autoSelectGroup.style.display = 'block';
        const stSel = document.getElementById('gen-active-student-select');
        if (stSel) stSel.value = '';
        renderFormFields(null);
      };

      manualBtn.onclick = () => {
        entryMode = 'manual';
        manualBtn.className = 'btn btn-primary btn-sm';
        autoBtn.className = 'btn btn-secondary btn-sm';
        if (autoSelectGroup) autoSelectGroup.style.display = 'none';
        renderFormFields(null);
      };
    }

    // Set default Ref and Date
    const refInput = document.getElementById('gen-active-ref-no');
    const dateInput = document.getElementById('gen-active-date');
    if (refInput) {
      const rand = Math.floor(100 + Math.random() * 900);
      refInput.value = `YSAICDS/Doc/${docType.toUpperCase()}/${new Date().getFullYear()}/${rand}`;
      refInput.oninput = () => updateLivePreview();
    }
    if (dateInput) {
      dateInput.value = new Date().toISOString().split('T')[0];
      dateInput.onchange = () => updateLivePreview();
    }

    // Load templates dropdown change
    const templatesSelect = document.getElementById('gen-active-template-select');
    if (templatesSelect) {
      templatesSelect.onchange = () => {
        renderFormFields(null);
      };
    }

    // Student Select change
    const studentSelect = document.getElementById('gen-active-student-select');
    if (studentSelect) {
      studentSelect.onchange = async () => {
        const regNo = studentSelect.value;
        if (!regNo) {
          renderFormFields(null);
          return;
        }
        const student = await VaultDB.get('students', regNo);
        renderFormFields(student);
      };
    }

    // Custom Fields
    const customContainer = document.getElementById('custom-placeholders-container');
    const addCustomBtn = document.getElementById('add-custom-placeholder-btn');
    if (addCustomBtn && customContainer) {
      addCustomBtn.onclick = () => {
        const id = `custom_${Date.now()}`;
        const div = document.createElement('div');
        div.className = 'flex gap-2 align-center custom-field-row';
        div.style.marginBottom = '0.5rem';
        div.innerHTML = `
          <input type="text" class="form-control custom-key-input" placeholder="Field Tag (e.g. GuideName)" style="font-size: 0.8rem; padding: 0.35rem 0.5rem; flex: 1;" required>
          <input type="text" class="form-control custom-val-input" placeholder="Value" style="font-size: 0.8rem; padding: 0.35rem 0.5rem; flex: 1.5;" required>
          <button class="btn btn-danger btn-sm delete-custom-field-row-btn" style="padding: 0.35rem 0.5rem;"><i class="fas fa-trash-alt"></i></button>
        `;
        customContainer.appendChild(div);
        
        const keyInput = div.querySelector('.custom-key-input');
        const valInput = div.querySelector('.custom-val-input');
        const delBtn = div.querySelector('.delete-custom-field-row-btn');

        keyInput.oninput = updateLivePreview;
        valInput.oninput = updateLivePreview;
        delBtn.onclick = () => {
          div.remove();
          updateLivePreview();
        };
      };
    }

    const getFormValues = () => {
      const vals = {};
      document.querySelectorAll('.gen-field-input').forEach(input => {
        vals[input.getAttribute('data-key')] = input.value.trim();
      });
      document.querySelectorAll('.custom-field-row').forEach(row => {
        const key = row.querySelector('.custom-key-input').value.trim();
        const val = row.querySelector('.custom-val-input').value.trim();
        if (key) {
          vals[key] = val;
        }
      });
      vals.refNo = refInput ? refInput.value.trim() : '';
      vals.date = dateInput ? dateInput.value : '';
      return vals;
    };

    const updateLivePreview = async () => {
      const previewArea = document.getElementById('active-document-live-preview');
      if (!previewArea) return;

      const templateId = templatesSelect ? templatesSelect.value : 'system';
      const values = getFormValues();

      if (templateId === 'system') {
        const formattedDate = values.date ? new Date(values.date).toLocaleDateString('en-GB', { day: 'numeric', month: 'long', year: 'numeric' }) : new Date().toLocaleDateString('en-GB', { day: 'numeric', month: 'long', year: 'numeric' });
        
        let contentHtml = '';
        if (docType === 'character') {
          contentHtml = `This is to certify that <strong>Mr./Ms. ${values.name || 'Student Name'}</strong>, registration number <strong>${values.regNo || 'N/A'}</strong>, has been a student of this school in the <strong>${values.programme || 'Program Name'}</strong> programme from Batch <strong>${values.batch || 'Batch Year'}</strong>. During his/her tenure, his/her conduct has been exemplary and he/she bears an excellent moral character.`;
        } else if (docType === 'bonafide') {
          contentHtml = `This is to certify that <strong>Mr./Ms. ${values.name || 'Student Name'}</strong>, registration number <strong>${values.regNo || 'N/A'}</strong>, is a bonafide student of the <strong>${values.programme || 'Program Name'}</strong> programme at the Yogananda School of AI, Computer and Data Sciences, Shoolini University.`;
        } else if (docType === 'noc') {
          contentHtml = `This is to certify that <strong>Mr./Ms. ${values.name || 'Student Name'}</strong>, registration number <strong>${values.regNo || 'N/A'}</strong>, is a registered student in the <strong>${values.programme || 'Program Name'}</strong> programme. The department has No Objection to his/her participation in external research collaborations, training programs, or industrial internships.`;
        } else {
          contentHtml = `This official document is issued to certify credentials for <strong>Mr./Ms. ${values.name || 'Student Name'}</strong>, registration number <strong>${values.regNo || 'N/A'}</strong>, in the <strong>${values.programme || 'Program Name'}</strong> programme.`;
        }

        previewArea.innerHTML = `
          <div style="font-family: 'Outfit', sans-serif; color: #1f2937; line-height: 1.6; text-align: left;">
            <div style="text-align: center; border-bottom: 2px double #1f2937; padding-bottom: 0.5rem; margin-bottom: 1rem;">
              <h4 style="font-size: 0.95rem; font-weight: 800; margin: 0; color: #1e3a8a; text-transform: uppercase;">Yogananda School of AI, Computer and Data Sciences</h4>
              <div style="font-size: 0.65rem; color: #6b7280; margin-top: 0.1rem;">Solan, Himachal Pradesh, India - 173229 | Email: dean.ysaicds@shooliniuniversity.com</div>
            </div>
            
            <div style="display: flex; justify-content: space-between; font-size: 0.75rem; margin-bottom: 1.5rem;">
              <div><strong>Ref:</strong> ${values.refNo}</div>
              <div><strong>Date:</strong> ${formattedDate}</div>
            </div>

            <div style="text-align: center; font-size: 0.95rem; font-weight: 800; text-decoration: underline; margin-bottom: 1.5rem; text-transform: uppercase;">
              ${docNames[docType].toUpperCase()}
            </div>

            <div style="font-size: 0.85rem; text-align: justify; margin-bottom: 2.5rem;" contenteditable="true" id="generated-doc-body-editable">
              <p>${contentHtml}</p>
            </div>

            <div style="display: flex; justify-content: space-between; font-size: 0.75rem; padding: 0 0.5rem;">
              <div style="text-align: center; width: 140px;">
                <div style="border-top: 1px solid #9ca3af; margin-bottom: 0.2rem;"></div>
                <strong>Research Supervisor</strong>
              </div>
              <div style="text-align: center; width: 140px;">
                <div style="border-top: 1px solid #9ca3af; margin-bottom: 0.2rem;"></div>
                <strong>Dean / Head of School</strong>
              </div>
            </div>
          </div>
        `;
        const genBtn = document.getElementById('trigger-gen-and-export');
        if (genBtn) genBtn.innerHTML = '<i class="fas fa-print"></i> Print Predefined Layout';
      } else {
        const template = await VaultDB.get('templates', templateId);
        if (!template) return;
        const version = template.versions[template.versions.length - 1];
        const fileExt = version.fileName.split('.').pop().toLowerCase();
        
        let fileIcon = 'fa-file-word text-primary';
        if (fileExt === 'xlsx' || fileExt === 'xls') fileIcon = 'fa-file-excel text-success';
        if (fileExt === 'pdf') fileIcon = 'fa-file-pdf text-danger';

        previewArea.innerHTML = `
          <div style="font-family: 'Outfit', sans-serif; text-align: center; padding: 2rem 1rem; height: 100%; display: flex; flex-direction: column; justify-content: center; align-items: center;">
            <i class="fas ${fileIcon}" style="font-size: 4rem; margin-bottom: 1rem;"></i>
            <h4 class="font-bold" style="font-size: 1.1rem; color: var(--text);">${template.name} Selected</h4>
            <p class="text-muted" style="font-size: 0.8rem; max-width: 320px; margin: 0.25rem 0 1.25rem 0; line-height: 1.4;">
              File: <strong>${version.fileName}</strong> (v${version.version})<br>
              Generates document preserving all original borders, headers, footers, logos, fonts, margins, and alignments 100% exactly as uploaded.
            </p>
            
            <div style="background-color: var(--background); padding: 0.75rem; border-radius: var(--radius-sm); border: 1px solid var(--border); text-align: left; width: 100%; max-width: 340px; box-sizing: border-box;">
              <strong style="font-size: 0.75rem; display: block; margin-bottom: 0.4rem; color: var(--primary);">Mapped Placeholders:</strong>
              <div style="font-family: monospace; font-size: 0.75rem; max-height: 120px; overflow-y: auto; display: flex; flex-direction: column; gap: 0.25rem;">
                ${Object.entries(values).map(([k, v]) => `
                  <div class="flex justify-between" style="border-bottom: 1px dashed var(--border); padding-bottom: 0.15rem;">
                    <span style="color: var(--text-muted);">{{${k}}}</span>
                    <span style="font-weight: 600; max-width: 180px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">${v || '(blank)'}</span>
                  </div>
                `).join('')}
              </div>
            </div>
          </div>
        `;
        const genBtn = document.getElementById('trigger-gen-and-export');
        if (genBtn) genBtn.innerHTML = `<i class="fas fa-download"></i> Generate & Download (${fileExt.toUpperCase()})`;
      }
    };

    // Trigger Single Generation & Export
    const triggerGenBtn = document.getElementById('trigger-gen-and-export');
    if (triggerGenBtn) {
      triggerGenBtn.onclick = async () => {
        if (!Auth.hasPermission('templates.download')) {
          appController.showToast('Access Denied: Template download/export permission required.', 'danger');
          return;
        }
        const templateId = templatesSelect ? templatesSelect.value : 'system';
        const values = getFormValues();

        if (templateId === 'system') {
          const editableBody = document.getElementById('generated-doc-body-editable');
          if (!editableBody) return;

          const printWindow = window.open('', '_blank', 'width=800,height=900');
          if (!printWindow) {
            alert('Pop-up blocker is preventing document generation.');
            return;
          }

          const formattedDateString = values.date ? new Date(values.date).toLocaleDateString('en-GB', { day: 'numeric', month: 'long', year: 'numeric' }) : new Date().toLocaleDateString('en-GB', { day: 'numeric', month: 'long', year: 'numeric' });
          const templateHtml = `
            <!DOCTYPE html>
            <html>
            <head>
              <title>${docNames[docType].toUpperCase()} - ${values.refNo}</title>
              <style>
                @import url('https://fonts.googleapis.com/css2?family=Outfit:wght@300;400;500;700;800&display=swap');
                body { font-family: 'Outfit', sans-serif; color: #1f2937; padding: 3rem; margin: 0; background: #fff; }
                p { text-align: justify; line-height: 1.8; margin: 1.25rem 0; }
              </style>
            </head>
            <body>
              <div style="text-align: center; border-bottom: 2px double #1f2937; padding-bottom: 1rem; margin-bottom: 1.5rem;">
                <h2 style="font-size: 1.35rem; font-weight: 800; margin: 0; color: #1e3a8a; text-transform: uppercase;">Yogananda School of AI, Computer and Data Sciences</h2>
                <div style="font-size: 0.8rem; color: #4b5563; margin-top: 0.25rem; font-weight: 600;">SHOOLINI UNIVERSITY OF BIOTECHNOLOGY AND MANAGEMENT SCIENCES</div>
                <div style="font-size: 0.75rem; color: #6b7280; margin-top: 0.1rem;">Solan, Himachal Pradesh, India - 173229 | Email: dean.ysaicds@shooliniuniversity.com</div>
              </div>
              <div style="display: flex; justify-content: space-between; font-size: 0.9rem; margin-bottom: 2.5rem;">
                <div><strong>Ref:</strong> ${values.refNo}</div>
                <div><strong>Date:</strong> ${formattedDateString}</div>
              </div>
              <div style="text-align: center; font-size: 1.2rem; font-weight: 800; text-decoration: underline; margin-bottom: 2.5rem; text-transform: uppercase;">
                ${docNames[docType].toUpperCase()}
              </div>
              <div style="font-size: 1.05rem;">
                ${editableBody.innerHTML}
              </div>
              <div style="display: flex; justify-content: space-between; margin-top: 6rem; font-size: 0.9rem; padding: 0 1rem; page-break-inside: avoid;">
                <div style="text-align: center; width: 200px;">
                  <div style="border-top: 1px solid #9ca3af; margin-bottom: 0.4rem;"></div>
                  <strong>Research Supervisor</strong>
                </div>
                <div style="text-align: center; width: 200px;">
                  <div style="border-top: 1px solid #9ca3af; margin-bottom: 0.4rem;"></div>
                  <strong>Dean / Head of School</strong>
                </div>
              </div>
            </body>
            </html>
          `;
          printWindow.document.write(templateHtml);
          printWindow.document.close();
          setTimeout(() => printWindow.print(), 300);

          // Archive log
          const historyRecord = {
            docId: values.refNo,
            name: `${docNames[docType]}: ${values.name || 'Manual'}`,
            category: 'Generated',
            docType: docType,
            studentName: values.name || 'Manual Entry',
            studentRegNo: values.regNo || '',
            generatedBy: session.name,
            dateGenerated: new Date().toISOString(),
            uploadDate: new Date().toISOString(),
            purpose: editableBody.innerHTML,
            fileContent: ''
          };
          await VaultDB.put('documents', historyRecord);
          await VaultDB.addLog(session.username, session.name, 'GENERATE_DOCUMENT', `Printed predefined system layout for ${docNames[docType]} (${values.refNo})`);
          appController.showToast('Predefined document printed and archived.', 'success');
          appController.navigateTo('templates_detail');
        } else {
          await UI.loadDocxLibraries();
          const template = await VaultDB.get('templates', templateId);
          if (!template) return;
          const version = template.versions[template.versions.length - 1];
          const fileExt = version.fileName.split('.').pop().toLowerCase();
          const resolvedTemplateData = await VaultStorage.resolveToDataUrl(version.fileContent);
          const base64Content = resolvedTemplateData.split(',')[1] || resolvedTemplateData;
          
          const binaryString = window.atob(base64Content);
          const len = binaryString.length;
          const bytes = new Uint8Array(len);
          for (let i = 0; i < len; i++) {
            bytes[i] = binaryString.charCodeAt(i);
          }

          appController.showToast('Processing file template...', 'info');

          let generatedBlob = null;
          let filename = `Generated_${docNames[docType].replace(/\s+/g, '_')}_${(values.name || 'Student').replace(/\s+/g, '_')}.${fileExt}`;

          if (fileExt === 'docx') {
            const zip = new window.PizZip(bytes.buffer);
            const doc = new window.docxtemplater(zip, { paragraphLoop: true, linebreaks: true });
            
            const reps = { ...values };
            reps.StudentName = values.name;
            reps.FatherName = values.fatherName;
            reps.MotherName = values.motherName;
            reps.RegistrationNo = values.regNo;
            reps.RollNo = values.rollNo;
            reps.Program = values.programme || values.program;
            reps.Semester = values.semester;
            reps.Department = values.department;
            reps.Date = values.date ? new Date(values.date).toLocaleDateString('en-GB', { day: 'numeric', month: 'long', year: 'numeric' }) : '';
            reps.RefNo = values.refNo;

            doc.setData(reps);
            doc.render();
            generatedBlob = doc.getZip().generate({
              type: 'blob',
              mimeType: 'application/vnd.openxmlformats-officedocument.wordprocessingml.document'
            });
          } 
          else if (fileExt === 'xlsx' || fileExt === 'xls') {
            const workbook = new ExcelJS.Workbook();
            await workbook.xlsx.load(bytes.buffer);
            
            const repsMap = {};
            Object.entries(values).forEach(([k, v]) => {
              repsMap[`{{${k}}}`] = v;
              repsMap[`{{${k.toUpperCase()}}}`] = v;
            });
            repsMap['{{StudentName}}'] = values.name;
            repsMap['{{FatherName}}'] = values.fatherName;
            repsMap['{{RegistrationNo}}'] = values.regNo;
            repsMap['{{Program}}'] = values.programme || values.program;
            repsMap['{{Date}}'] = values.date ? new Date(values.date).toLocaleDateString('en-GB', { day: 'numeric', month: 'long', year: 'numeric' }) : '';
            repsMap['{{RefNo}}'] = values.refNo;

            workbook.eachSheet(sheet => {
              sheet.eachRow(row => {
                row.eachCell(cell => {
                  if (cell.value && typeof cell.value === 'string') {
                    let val = cell.value;
                    let replaced = false;
                    for (const [key, replacement] of Object.entries(repsMap)) {
                      if (val.includes(key)) {
                        val = val.replace(new RegExp(key.replace(/[-\/\\^$*+?.()|[\]{}]/g, '\\$&'), 'g'), replacement || '');
                        replaced = true;
                      }
                    }
                    if (replaced) cell.value = val;
                  }
                });
              });
            });
            const buffer = await workbook.xlsx.writeBuffer();
            generatedBlob = new Blob([buffer], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' });
          } 
          else {
            generatedBlob = new Blob([bytes.buffer], { type: fileExt === 'pdf' ? 'application/pdf' : 'image/' + fileExt });
            filename = `Template_${version.fileName}`;
          }

          const reader = new FileReader();
          reader.readAsDataURL(generatedBlob);
          reader.onloadend = async () => {
            const base64Data = reader.result;
            
            const historyRecord = {
              docId: values.refNo,
              name: `${docNames[docType]}: ${values.name || 'Manual'}`,
              category: 'Generated',
              docType: docType,
              studentName: values.name || 'Manual Entry',
              studentRegNo: values.regNo || '',
              generatedBy: session.name,
              dateGenerated: new Date().toISOString(),
              uploadDate: new Date().toISOString(),
              purpose: `Generated using custom template: ${version.fileName} (v${version.version}).`,
              fileContent: base64Data
            };
            
            await VaultDB.put('documents', historyRecord);
            await VaultDB.addLog(session.username, session.name, 'GENERATE_DOCUMENT', `Generated custom template ${docNames[docType]} (${values.refNo}) for ${values.name}`);
            
            const url = URL.createObjectURL(generatedBlob);
            const link = document.createElement('a');
            link.href = url;
            link.download = filename;
            document.body.appendChild(link);
            link.click();
            document.body.removeChild(link);
            URL.revokeObjectURL(url);
            
            appController.showToast('Document generated and archived.', 'success');
            appController.navigateTo('templates_detail');
          };
        }
      };
    }

    // Dynamic initial form draw
    renderFormFields(null);

    // Batch Generation checklists
    const batchSelectAll = document.getElementById('batch-select-all-students');
    if (batchSelectAll) {
      batchSelectAll.onclick = () => {
        const checked = batchSelectAll.checked;
        document.querySelectorAll('.batch-student-checkbox').forEach(cb => {
          cb.checked = checked;
        });
        updateBatchCount();
      };
    }

    const updateBatchCount = () => {
      const count = document.querySelectorAll('.batch-student-checkbox:checked').length;
      const cntLabel = document.getElementById('batch-selected-count');
      if (cntLabel) cntLabel.innerText = `${count} ${count === 1 ? 'student' : 'students'} selected`;
    };

    document.querySelectorAll('.batch-student-checkbox').forEach(cb => {
      cb.onchange = updateBatchCount;
    });

    const batchSearch = document.getElementById('batch-filter-search');
    const batchProgram = document.getElementById('batch-filter-program');
    const batchYear = document.getElementById('batch-filter-batch');

    const applyBatchFilters = () => {
      if (!batchSearch) return;
      const q = batchSearch.value.trim().toLowerCase();
      const p = batchProgram ? batchProgram.value.toLowerCase() : '';
      const y = batchYear ? batchYear.value.trim().toLowerCase() : '';

      document.querySelectorAll('.batch-student-row').forEach(row => {
        const name = row.getAttribute('data-name');
        const reg = row.getAttribute('data-reg');
        const prog = row.getAttribute('data-prog');
        const batch = row.getAttribute('data-batch');

        const matchesQ = !q || name.includes(q) || reg.includes(q);
        const matchesP = !p || prog.includes(p);
        const matchesY = !y || batch.includes(y);

        if (matchesQ && matchesP && matchesY) {
          row.style.display = '';
        } else {
          row.style.display = 'none';
        }
      });
    };

    if (batchSearch) batchSearch.oninput = applyBatchFilters;
    if (batchProgram) batchProgram.onchange = applyBatchFilters;
    if (batchYear) batchYear.oninput = applyBatchFilters;

    // Trigger Batch Compilation & ZIP Download
    const triggerBatchBtn = document.getElementById('trigger-batch-compile');
    if (triggerBatchBtn) {
      triggerBatchBtn.onclick = async () => {
        if (!Auth.hasPermission('templates.download')) {
          appController.showToast('Access Denied: Template download/export permission required.', 'danger');
          return;
        }
        const selectedCbs = document.querySelectorAll('.batch-student-checkbox:checked');
        if (selectedCbs.length === 0) {
          appController.showToast('Please select at least one student for batch generation.', 'warning');
          return;
        }

        const templSel = document.getElementById('batch-template-select');
        const templateId = templSel ? templSel.value : 'system';
        const batchRefInput = document.getElementById('batch-ref-prefix');
        const prefix = batchRefInput ? batchRefInput.value.trim() : `YSAICDS/${docType.toUpperCase()}/`;

        if (templateId === 'system') {
          appController.showToast('Batch generation is only supported for custom file templates (.docx, .xlsx). Please upload and select a template.', 'warning');
          return;
        }

        await UI.loadDocxLibraries();
        const template = await VaultDB.get('templates', templateId);
        if (!template) return;
        const version = template.versions[template.versions.length - 1];
        const fileExt = version.fileName.split('.').pop().toLowerCase();
        const resolvedTemplateData = await VaultStorage.resolveToDataUrl(version.fileContent);
        const base64Content = resolvedTemplateData.split(',')[1] || resolvedTemplateData;
        
        const binaryString = window.atob(base64Content);
        const len = binaryString.length;
        const bytes = new Uint8Array(len);
        for (let i = 0; i < len; i++) {
          bytes[i] = binaryString.charCodeAt(i);
        }

        appController.showToast('Compiling batch archive zip...', 'info');

        const zip = new window.PizZip();
        let fileIndex = 1;

        for (const cb of selectedCbs) {
          const regNo = cb.value;
          const scholar = await VaultDB.get('students', regNo);
          if (!scholar) continue;

          const refNo = `${prefix}${new Date().getFullYear()}/${fileIndex++}`;
          const formattedDate = new Date().toLocaleDateString('en-GB', { day: 'numeric', month: 'long', year: 'numeric' });
          
          const reps = {
            name: scholar.name || '',
            regNo: scholar.regNo || '',
            enrollNo: scholar.type === 'PhD' ? '' : (scholar.rollNo || scholar.enrollNo || 'N/A'),
            rollNo: scholar.type === 'PhD' ? '' : (scholar.rollNo || scholar.enrollNo || 'N/A'),
            supervisor: scholar.supervisor || '',
            guide: scholar.supervisor || '',
            coSupervisor: scholar.coSupervisor || 'None',
            specialization: scholar.specialization || scholar.researchArea || '',
            researchArea: scholar.specialization || scholar.researchArea || '',
            date: formattedDate,
            refNo: refNo,
            email: scholar.email || '',
            mobile: scholar.mobile || '',
            admissionDate: scholar.admissionDate || '',
            programme: scholar.programme || '',
            program: scholar.programme || '',
            semester: scholar.semester || 'N/A',
            department: 'YSAICDS, Shoolini University',
            dept: 'YSAICDS',
            batch: scholar.batch || '',
            
            StudentName: scholar.name,
            FatherName: scholar.fatherName || '',
            MotherName: scholar.motherName || '',
            RegistrationNo: scholar.regNo,
            Program: scholar.programme,
            Date: formattedDate,
            RefNo: refNo,
            Department: 'YSAICDS, Shoolini University'
          };

          if (fileExt === 'docx') {
            const docZip = new window.PizZip(bytes.buffer);
            const doc = new window.docxtemplater(docZip, { paragraphLoop: true, linebreaks: true });
            doc.setData(reps);
            doc.render();
            const output = doc.getZip().generate({ type: 'arraybuffer' });
            zip.file(`${scholar.name.replace(/\s+/g, '_')}_${scholar.regNo}.docx`, output);
          } 
          else if (fileExt === 'xlsx' || fileExt === 'xls') {
            const workbook = new ExcelJS.Workbook();
            await workbook.xlsx.load(bytes.buffer);

            const repsMap = {};
            Object.entries(reps).forEach(([k, v]) => {
              repsMap[`{{${k}}}`] = v;
              repsMap[`{{${k.toUpperCase()}}}`] = v;
            });

            workbook.eachSheet(sheet => {
              sheet.eachRow(row => {
                row.eachCell(cell => {
                  if (cell.value && typeof cell.value === 'string') {
                    let val = cell.value;
                    let replaced = false;
                    for (const [key, replacement] of Object.entries(repsMap)) {
                      if (val.includes(key)) {
                        val = val.replace(new RegExp(key.replace(/[-\/\\^$*+?.()|[\]{}]/g, '\\$&'), 'g'), replacement || '');
                        replaced = true;
                      }
                    }
                    if (replaced) cell.value = val;
                  }
                });
              });
            });
            const buffer = await workbook.xlsx.writeBuffer();
            zip.file(`${scholar.name.replace(/\s+/g, '_')}_${scholar.regNo}.xlsx`, buffer);
          }

          const historyRecord = {
            docId: refNo,
            name: `${docNames[docType]} Batch: ${scholar.name}`,
            category: 'Generated',
            docType: docType,
            studentName: scholar.name,
            studentRegNo: scholar.regNo,
            generatedBy: session.name,
            dateGenerated: new Date().toISOString(),
            uploadDate: new Date().toISOString(),
            purpose: `Batch generated using template: ${version.fileName} (v${version.version}).`,
            fileContent: ''
          };
          await VaultDB.put('documents', historyRecord);
        }

        const zipBlob = zip.generate({ type: 'blob' });
        const url = URL.createObjectURL(zipBlob);
        const link = document.createElement('a');
        link.href = url;
        link.download = `Batch_${docNames[docType].replace(/\s+/g, '_')}_${Date.now()}.zip`;
        document.body.appendChild(link);
        link.click();
        document.body.removeChild(link);
        URL.revokeObjectURL(url);

        await VaultDB.addLog(session.username, session.name, 'GENERATE_BATCH_DOCUMENTS', `Compiled batch ZIP archive for ${selectedCbs.length} ${docNames[docType]} records.`);
        appController.showToast(`Batch generation complete! ZIP downloaded.`, 'success');
        appController.navigateTo('templates_detail');
      };
    }

    // Tab Templates Management handlers
    const uploadForm = document.getElementById('detail-upload-template-form');
    if (uploadForm) {
      uploadForm.onsubmit = async (e) => {
        e.preventDefault();
        if (!Auth.hasPermission('templates.upload')) {
          appController.showToast('Access Denied: Template upload permission required.', 'danger');
          return;
        }
        const name = document.getElementById('detail-templ-name').value.trim();
        const fileInput = document.getElementById('detail-templ-file');
        const version = document.getElementById('detail-templ-version').value.trim();
        const desc = document.getElementById('detail-templ-desc').value.trim();

        if (fileInput.files.length === 0) return;
        const file = fileInput.files[0];

        try {
          appController.showToast('Uploading template to Vault database...', 'info');
          const base64 = await UI.readFileAsBase64(file);

          let detectedPlaceholders = [];
          if (file.name.endsWith('.docx')) {
            detectedPlaceholders = await UI.extractDocxPlaceholders(base64);
          }

          const templateId = `T-${Date.now()}`;
          const newVersion = {
            version,
            fileName: file.name,
            fileContent: base64,
            uploadedBy: session.name,
            uploadDate: new Date().toLocaleDateString('en-GB'),
            changeNotes: desc || 'Initial template design upload.'
          };

          const newTemplate = {
            templateId,
            name,
            category: docType,
            description: desc,
            targetProgram: ['All Programs'],
            targetDept: 'YSAICDS',
            currentVersion: version,
            lastUpdated: new Date().toLocaleString(),
            uploadedBy: session.name,
            isDefault: typeTemplates.length === 0,
            placeholders: detectedPlaceholders,
            versions: [newVersion]
          };

          await VaultDB.put('templates', newTemplate);
          await VaultDB.addLog(session.username, session.name, 'UPLOAD_TEMPLATE', `Registered new master template for ${docNames[docType]}: ${name}`);
          
          appController.showToast('Master template registered successfully.', 'success');
          appController.navigateTo('templates_detail');
        } catch (err) {
          appController.showToast(err.message, 'danger');
        }
      };
    }

    // Set template as default
    document.querySelectorAll('.set-template-default-btn').forEach(btn => {
      btn.onclick = async () => {
        if (!Auth.hasPermission('templates.edit')) {
          appController.showToast('Access Denied: Template edit permission required.', 'danger');
          return;
        }
        const tid = btn.getAttribute('data-tid');
        for (const t of typeTemplates) {
          t.isDefault = (t.templateId === tid);
          await VaultDB.put('templates', t);
        }
        appController.showToast('Default template updated.', 'success');
        appController.navigateTo('templates_detail');
      };
    });

    // Download template design file
    document.querySelectorAll('.download-templ-file-btn').forEach(btn => {
      btn.onclick = async () => {
        if (!Auth.hasPermission('templates.download')) {
          appController.showToast('Access Denied: Template download permission required.', 'danger');
          return;
        }
        const tid = btn.getAttribute('data-tid');
        const t = await VaultDB.get('templates', tid);
        if (!t) return;
        const latest = t.versions[t.versions.length - 1];
        const link = document.createElement('a');
        link.href = latest.fileContent;
        link.download = latest.fileName;
        document.body.appendChild(link);
        link.click();
        document.body.removeChild(link);
      };
    });

    // Delete template design
    document.querySelectorAll('.delete-templ-btn').forEach(btn => {
      btn.onclick = async () => {
        if (!Auth.hasPermission('templates.delete')) {
          appController.showToast('Access Denied: Template delete permission required.', 'danger');
          return;
        }
        const tid = btn.getAttribute('data-tid');
        if (confirm('Are you sure you want to permanently delete this master template?')) {
          await VaultDB.delete('templates', tid);
          appController.showToast('Template deleted.', 'success');
          appController.navigateTo('templates_detail');
        }
      };
    });

    // Tab History Downloads & Actions
    document.querySelectorAll('.download-history-file-btn').forEach(btn => {
      btn.onclick = async () => {
        if (!Auth.hasPermission('templates.download')) {
          appController.showToast('Access Denied: Template download permission required.', 'danger');
          return;
        }
        const docId = btn.getAttribute('data-id');
        const record = await VaultDB.get('documents', docId);
        if (!record) return;

        if (record.fileContent) {
          const link = document.createElement('a');
          link.href = record.fileContent;
          const mime = record.fileContent.split(';')[0].split(':')[1];
          let ext = 'docx';
          if (mime === 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet') ext = 'xlsx';
          if (mime === 'application/pdf') ext = 'pdf';
          
          link.download = `${record.name.replace(/\s+/g, '_')}_${record.docId}.${ext}`;
          document.body.appendChild(link);
          link.click();
          document.body.removeChild(link);
        } else if (record.purpose) {
          const printWindow = window.open('', '_blank', 'width=800,height=900');
          if (!printWindow) {
            alert('Pop-up blocker is preventing document generation.');
            return;
          }
          const formattedDateString = new Date(record.dateGenerated || record.uploadDate).toLocaleDateString('en-GB', { day: 'numeric', month: 'long', year: 'numeric' });
          const templateHtml = `
            <!DOCTYPE html>
            <html>
            <head>
              <title>${docNames[docType].toUpperCase()} - ${record.docId}</title>
              <style>
                @import url('https://fonts.googleapis.com/css2?family=Outfit:wght@300;400;500;700;800&display=swap');
                body { font-family: 'Outfit', sans-serif; color: #1f2937; padding: 3rem; margin: 0; background: #fff; }
                p { text-align: justify; line-height: 1.8; margin: 1.25rem 0; }
              </style>
            </head>
            <body>
              <div style="text-align: center; border-bottom: 2px double #1f2937; padding-bottom: 1rem; margin-bottom: 1.5rem;">
                <h2 style="font-size: 1.35rem; font-weight: 800; margin: 0; color: #1e3a8a; text-transform: uppercase;">Yogananda School of AI, Computer and Data Sciences</h2>
                <div style="font-size: 0.8rem; color: #4b5563; margin-top: 0.25rem; font-weight: 600;">SHOOLINI UNIVERSITY OF BIOTECHNOLOGY AND MANAGEMENT SCIENCES</div>
                <div style="font-size: 0.75rem; color: #6b7280; margin-top: 0.1rem;">Solan, Himachal Pradesh, India - 173229 | Email: dean.ysaicds@shooliniuniversity.com</div>
              </div>
              <div style="display: flex; justify-content: space-between; font-size: 0.9rem; margin-bottom: 2.5rem;">
                <div><strong>Ref:</strong> ${record.docId}</div>
                <div><strong>Date:</strong> ${formattedDateString}</div>
              </div>
              <div style="text-align: center; font-size: 1.2rem; font-weight: 800; text-decoration: underline; margin-bottom: 2.5rem; text-transform: uppercase;">
                ${docNames[docType].toUpperCase()}
              </div>
              <div style="font-size: 1.05rem;">
                ${record.purpose}
              </div>
              <div style="display: flex; justify-content: space-between; margin-top: 6rem; font-size: 0.9rem; padding: 0 1rem; page-break-inside: avoid;">
                <div style="text-align: center; width: 200px;">
                  <div style="border-top: 1px solid #9ca3af; margin-bottom: 0.4rem;"></div>
                  <strong>Research Supervisor</strong>
                </div>
                <div style="text-align: center; width: 200px;">
                  <div style="border-top: 1px solid #9ca3af; margin-bottom: 0.4rem;"></div>
                  <strong>Dean / Head of School</strong>
                </div>
              </div>
            </body>
            </html>
          `;
          printWindow.document.write(templateHtml);
          printWindow.document.close();
          setTimeout(() => printWindow.print(), 300);
        }
      };
    });

    document.querySelectorAll('.delete-history-doc-btn').forEach(btn => {
      btn.onclick = async () => {
        if (!Auth.hasPermission('templates.delete')) {
          appController.showToast('Access Denied: Template delete permission required.', 'danger');
          return;
        }
        const docId = btn.getAttribute('data-id');
        if (confirm('Permanently delete generated document from archives?')) {
          await VaultDB.delete('documents', docId);
          appController.showToast('Document deleted.', 'success');
          appController.navigateTo('templates_detail');
        }
      };
    });
  }

  static async bindGenerateDocEvents(appController, session) {
    const categorySelect = document.getElementById('gen-doc-category');
    const templateSelectGroup = document.getElementById('gen-template-select-group');
    const templateSelect = document.getElementById('gen-template-select');
    const scholarSelect = document.getElementById('gen-scholar-select');
    const refInput = document.getElementById('gen-doc-ref');
    const dateInput = document.getElementById('gen-doc-date');
    const previewBtn = document.getElementById('generate-preview-btn');
    const printBtn = document.getElementById('print-generated-doc-btn');
    const previewContainer = document.getElementById('live-preview-editor-container');
    const customNotice = document.getElementById('custom-template-notice');
    const downloadCustomLink = document.getElementById('download-custom-template-file');

    if (dateInput) {
      dateInput.value = new Date().toISOString().split('T')[0];
    }

    const CATEGORY_NAMES = {
      bonafide: 'Bonafide Certificate',
      character: 'Character Certificate',
      equivalence: 'Equivalence Certificate',
      guide_allotment: 'Guide Allotment Letter',
      lor: 'Letter of Recommendation (LOR)',
      noc: 'No Objection Certificate (NOC)',
      synopsis_notice: 'PhD Synopsis Notice',
      synopsis_viva: 'PhD Synopsis Viva Notice',
      thesis_notice: 'PhD Thesis Notice',
      thesis_viva: 'PhD Thesis Viva Notice',
      dept_notice: 'Departmental Notice',
      synopsis_forwarding: 'Synopsis Forwarding Letter',
      thesis_forwarding: 'Thesis Forwarding Letter'
    };

    const updateTemplateDropdown = async () => {
      const category = categorySelect.value;
      if (!category) {
        templateSelectGroup.style.display = 'none';
        return;
      }

      const allTemplates = await VaultDB.getAll('templates');
      const filteredTemplates = allTemplates.filter(t => t.category === category);

      if (filteredTemplates.length > 0) {
        templateSelectGroup.style.display = 'block';
        let optionsHtml = '<option value="system">-- Use System Layout (HTML) --</option>';
        for (const t of filteredTemplates) {
          optionsHtml += `<option value="${t.templateId}">${t.name} (v${t.currentVersion})</option>`;
        }
        templateSelect.innerHTML = optionsHtml;
      } else {
        templateSelectGroup.style.display = 'none';
        templateSelect.innerHTML = '<option value="system">-- Use System Layout (HTML) --</option>';
      }
    };

    const updatePreview = async () => {
      const category = categorySelect.value;
      const regNo = scholarSelect.value;
      const refNo = refInput.value.trim();
      const dateVal = dateInput.value;
      const selectedTemplateId = templateSelect.value;

      if (!category || !regNo) {
        previewContainer.innerHTML = `
          <div class="text-center text-muted" style="margin-top: 150px; width: 100%;">
            <i class="fas fa-wand-magic-sparkles" style="font-size: 3rem; color: var(--text-muted); opacity: 0.5; margin-bottom: 1rem;"></i>
            <p>Select a document category and a scholar to populate the live preview.</p>
          </div>
        `;
        printBtn.innerHTML = '<i class="fas fa-print"></i> Print / Save as PDF';
        printBtn.disabled = true;
        customNotice.style.display = 'none';
        return;
      }

      try {
        const scholar = await VaultDB.get('students', regNo);
        if (!scholar) return;

        // Check if custom template link notice should be shown
        const allTemplates = await VaultDB.getAll('templates');
        const customTempl = allTemplates.find(t => t.category === category);
        if (customTempl && customTempl.versions.length > 0) {
          customNotice.style.display = 'block';
          downloadCustomLink.onclick = (e) => {
            e.preventDefault();
            const latest = customTempl.versions[customTempl.versions.length - 1];
            const link = document.createElement('a');
            link.href = latest.fileContent;
            link.download = latest.fileName;
            document.body.appendChild(link);
            link.click();
            document.body.removeChild(link);
          };
        } else {
          customNotice.style.display = 'none';
        }

        if (selectedTemplateId && selectedTemplateId !== 'system') {
          // Custom Uploaded Template Selected
          const template = await VaultDB.get('templates', selectedTemplateId);
          if (!template || template.versions.length === 0) return;
          
          const version = template.versions[template.versions.length - 1];
          const fileExt = version.fileName.split('.').pop().toLowerCase();
          
          let fileTypeLabel = 'Document';
          let btnIcon = 'fa-file-word';
          if (fileExt === 'xlsx' || fileExt === 'xls') {
            fileTypeLabel = 'Spreadsheet';
            btnIcon = 'fa-file-excel';
          } else if (fileExt === 'pdf') {
            fileTypeLabel = 'PDF';
            btnIcon = 'fa-file-pdf';
          }

          previewContainer.innerHTML = `
            <div style="font-family: 'Outfit', sans-serif; text-align: center; padding: 3rem; background-color: var(--surface); border: 1px solid var(--border); border-radius: var(--radius-md); box-shadow: var(--shadow-sm); width: 100%; box-sizing: border-box;">
              <i class="fas ${fileExt === 'xlsx' || fileExt === 'xls' ? 'fa-file-excel text-success' : fileExt === 'pdf' ? 'fa-file-pdf text-danger' : 'fa-file-word text-primary'}" style="font-size: 4.5rem; margin-bottom: 1.5rem;"></i>
              <h3 style="font-size: 1.3rem; font-weight: bold; margin-bottom: 0.5rem; color: var(--text);">Uploaded ${fileTypeLabel} Template Selected</h3>
              <p class="text-muted" style="font-size: 0.9rem; max-width: 500px; margin: 0 auto 1.5rem auto; line-height: 1.6;">
                The file <strong>"${version.fileName}"</strong> (v${version.version}) will be processed. Dynamic placeholders inside the template will be replaced with scholar details, keeping formatting and layout exactly same.
              </p>
              
              <div style="background-color: var(--background); padding: 1.2rem; border-radius: var(--radius-md); border: 1px solid var(--border); text-align: left; max-width: 420px; margin: 0 auto; font-size: 0.85rem;">
                <strong style="color: var(--primary); display: block; margin-bottom: 0.5rem;"><i class="fas fa-tags"></i> Placeholders replaced:</strong>
                <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 0.4rem; font-family: monospace; color: var(--text);">
                  <div>{{name}}</div>
                  <div>{{regNo}}</div>
                  <div>{{rollNo}} / {{enrollNo}}</div>
                  <div>{{supervisor}} / {{guide}}</div>
                  <div>{{programme}} / {{program}}</div>
                  <div>{{semester}}</div>
                  <div>{{department}} / {{dept}}</div>
                  <div>{{researchArea}}</div>
                  <div>{{date}}</div>
                  <div>{{refNo}}</div>
                </div>
              </div>
            </div>
          `;
          
          printBtn.innerHTML = `<i class="fas ${btnIcon}"></i> Generate & Download ${fileTypeLabel}`;
          printBtn.disabled = false;
        } else {
          // Predefined System Layout (HTML)
          const html = UI.getFormattedTemplateContent(category, scholar, refNo, dateVal);
          previewContainer.innerHTML = html;
          printBtn.innerHTML = '<i class="fas fa-print"></i> Print / Save as PDF';
          printBtn.disabled = false;
        }
      } catch (err) {
        appController.showToast(err.message, 'danger');
      }
    };

    if (categorySelect) {
      categorySelect.onchange = async () => {
        const cat = categorySelect.value;
        if (cat) {
          const rand = Math.floor(100 + Math.random() * 900);
          refInput.value = `YSAICDS/PhD/${cat.toUpperCase()}/${new Date().getFullYear()}/${rand}`;
        }
        await updateTemplateDropdown();
        await updatePreview();
      };
    }

    if (templateSelect) templateSelect.onchange = updatePreview;
    if (scholarSelect) scholarSelect.onchange = updatePreview;
    if (previewBtn) previewBtn.onclick = updatePreview;

    const backBtn = document.getElementById('back-to-templates-repo');
    if (backBtn) {
      backBtn.onclick = () => {
        appController.navigateTo('templates');
      };
    }

    if (printBtn) {
      printBtn.onclick = async () => {
        const category = categorySelect.value;
        const regNo = scholarSelect.value;
        const refNo = refInput.value.trim();
        const dateVal = dateInput.value;
        const selectedTemplateId = templateSelect.value;

        try {
          const scholar = await VaultDB.get('students', regNo);
          if (!scholar) return;

          if (selectedTemplateId && selectedTemplateId !== 'system') {
            await UI.loadDocxLibraries();
            // Processing uploaded custom template (DOCX / EXCEL / PDF)
            const template = await VaultDB.get('templates', selectedTemplateId);
            if (!template || template.versions.length === 0) return;

            const version = template.versions[template.versions.length - 1];
            const fileExt = version.fileName.split('.').pop().toLowerCase();
            const resolvedTemplateData = await VaultStorage.resolveToDataUrl(version.fileContent);
            const base64Content = resolvedTemplateData.split(',')[1] || resolvedTemplateData;
            
            // Convert Base64 to ArrayBuffer
            const binaryString = window.atob(base64Content);
            const len = binaryString.length;
            const bytes = new Uint8Array(len);
            for (let i = 0; i < len; i++) {
              bytes[i] = binaryString.charCodeAt(i);
            }

            const formattedDate = dateVal ? new Date(dateVal).toLocaleDateString('en-GB', { day: 'numeric', month: 'long', year: 'numeric' }) : new Date().toLocaleDateString('en-GB', { day: 'numeric', month: 'long', year: 'numeric' });
            
            const replacements = {
              name: scholar.name || '',
              regNo: scholar.regNo || '',
              enrollNo: scholar.type === 'PhD' ? '' : (scholar.enrollNo || scholar.rollNo || 'N/A'),
              rollNo: scholar.type === 'PhD' ? '' : (scholar.rollNo || scholar.enrollNo || 'N/A'),
              supervisor: scholar.supervisor || '',
              guide: scholar.supervisor || '',
              coSupervisor: scholar.coSupervisor || 'None',
              specialization: scholar.specialization || scholar.researchArea || '',
              researchArea: scholar.specialization || scholar.researchArea || '',
              date: formattedDate,
              refNo: refNo,
              email: scholar.email || '',
              mobile: scholar.mobile || '',
              admissionDate: scholar.admissionDate || '',
              programme: scholar.programme || '',
              program: scholar.programme || '',
              semester: scholar.semester || 'N/A',
              department: 'YSAICDS, Shoolini University',
              dept: 'YSAICDS',
              batch: scholar.batch || ''
            };

            appController.showToast('Replacing placeholders and compiling file...', 'info');

            if (fileExt === 'docx') {
              // 1. Process Word document via Pizzip & docxtemplater
              const zip = new window.PizZip(bytes.buffer);
              const doc = new window.docxtemplater(zip, {
                paragraphLoop: true,
                linebreaks: true
              });
              doc.setData(replacements);
              doc.render();
              
              const outBlob = doc.getZip().generate({
                type: 'blob',
                mimeType: 'application/vnd.openxmlformats-officedocument.wordprocessingml.document'
              });
              
              const url = URL.createObjectURL(outBlob);
              const link = document.createElement('a');
              link.href = url;
              link.download = `Generated_${CATEGORY_NAMES[category].replace(/\s+/g, '_')}_${scholar.name.replace(/\s+/g, '_')}.docx`;
              document.body.appendChild(link);
              link.click();
              document.body.removeChild(link);
              URL.revokeObjectURL(url);
            } 
            else if (fileExt === 'xlsx' || fileExt === 'xls') {
              // 2. Process Excel spreadsheet via ExcelJS
              const workbook = new ExcelJS.Workbook();
              await workbook.xlsx.load(bytes.buffer);
              
              const repsMap = {
                '{{name}}': scholar.name || '',
                '{{regNo}}': scholar.regNo || '',
                '{{enrollNo}}': scholar.type === 'PhD' ? '' : (scholar.enrollNo || scholar.rollNo || 'N/A'),
                '{{rollNo}}': scholar.type === 'PhD' ? '' : (scholar.rollNo || scholar.enrollNo || 'N/A'),
                '{{supervisor}}': scholar.supervisor || '',
                '{{guide}}': scholar.supervisor || '',
                '{{coSupervisor}}': scholar.coSupervisor || 'None',
                '{{specialization}}': scholar.specialization || scholar.researchArea || '',
                '{{researchArea}}': scholar.specialization || scholar.researchArea || '',
                '{{date}}': formattedDate,
                '{{refNo}}': refNo,
                '{{email}}': scholar.email || '',
                '{{mobile}}': scholar.mobile || '',
                '{{admissionDate}}': scholar.admissionDate || '',
                '{{programme}}': scholar.programme || '',
                '{{program}}': scholar.programme || '',
                '{{semester}}': scholar.semester || 'N/A',
                '{{department}}': 'YSAICDS, Shoolini University',
                '{{dept}}': 'YSAICDS',
                '{{batch}}': scholar.batch || ''
              };

              workbook.eachSheet(sheet => {
                sheet.eachRow(row => {
                  row.eachCell(cell => {
                    if (cell.value && typeof cell.value === 'string') {
                      let val = cell.value;
                      let replaced = false;
                      for (const [key, replacement] of Object.entries(repsMap)) {
                        if (val.includes(key)) {
                          val = val.replace(new RegExp(key.replace(/[-\/\\^$*+?.()|[\]{}]/g, '\\$&'), 'g'), replacement);
                          replaced = true;
                        }
                      }
                      if (replaced) {
                        cell.value = val;
                      }
                    }
                  });
                });
              });

              const buffer = await workbook.xlsx.writeBuffer();
              const excelBlob = new Blob([buffer], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' });
              
              const url = URL.createObjectURL(excelBlob);
              const link = document.createElement('a');
              link.href = url;
              link.download = `Generated_${CATEGORY_NAMES[category].replace(/\s+/g, '_')}_${scholar.name.replace(/\s+/g, '_')}.xlsx`;
              document.body.appendChild(link);
              link.click();
              document.body.removeChild(link);
              URL.revokeObjectURL(url);
            } 
            else {
              // 3. Fallback for PDF: download/export template binary
              const link = document.createElement('a');
              link.href = version.fileContent;
              link.download = `Generated_${CATEGORY_NAMES[category].replace(/\s+/g, '_')}_${scholar.name.replace(/\s+/g, '_')}.pdf`;
              document.body.appendChild(link);
              link.click();
              document.body.removeChild(link);
            }

            // Save log record in archive
            const docObj = {
              docId: refNo,
              name: `${CATEGORY_NAMES[category]}: ${scholar.name} (Custom Uploaded Template)`,
              category: 'Generated',
              docType: CATEGORY_NAMES[category],
              generatedFor: scholar.name,
              studentRegNo: scholar.regNo,
              uploadedBy: session.name,
              uploadDate: new Date().toISOString(),
              fileBase64: '',
              purpose: `Generated using custom uploaded template file: ${version.fileName} (v${version.version}).`
            };

            await VaultDB.put('documents', docObj);
            await VaultDB.addLog(session.username, session.name, 'GENERATE_AUTOMATED_DOC', `Generated custom template document (${refNo}) for ${scholar.name}`);
            appController.showToast('Document generated and downloaded.', 'success');
            appController.navigateTo('templates');
          } else {
            // System Predefined Layout printing (HTML)
            const editableBody = document.getElementById('generated-doc-body-editable');
            if (!editableBody) return;

            const customContentHtml = editableBody.innerHTML;
            const printWindow = window.open('', '_blank', 'width=800,height=900');
            if (!printWindow) {
              alert('Pop-up blocker is preventing document generation.');
              return;
            }

            const formattedDateString = dateVal ? new Date(dateVal).toLocaleDateString('en-GB', { day: 'numeric', month: 'long', year: 'numeric' }) : new Date().toLocaleDateString('en-GB', { day: 'numeric', month: 'long', year: 'numeric' });
            const catTitle = CATEGORY_NAMES[category].toUpperCase();

            const templateHtml = `
              <!DOCTYPE html>
              <html>
              <head>
                <title>${catTitle} - ${refNo}</title>
                <style>
                  @import url('https://fonts.googleapis.com/css2?family=Outfit:wght@300;400;500;700;800&display=swap');
                  body {
                    font-family: 'Outfit', 'Inter', sans-serif;
                    color: #1f2937;
                    padding: 3rem;
                    margin: 0;
                    background: #fff;
                  }
                  p {
                    text-align: justify;
                    line-height: 1.8;
                    margin: 1.25rem 0;
                  }
                </style>
              </head>
              <body>
                <div style="text-align: center; border-bottom: 2px double #1f2937; padding-bottom: 1rem; margin-bottom: 1.5rem;">
                  <h2 style="font-size: 1.35rem; font-weight: 800; margin: 0; letter-spacing: 0.5px; color: #1e3a8a; text-transform: uppercase;">Yogananda School of AI, Computer and Data Sciences</h2>
                  <div style="font-size: 0.8rem; color: #4b5563; margin-top: 0.25rem; font-weight: 600;">SHOOLINI UNIVERSITY OF BIOTECHNOLOGY AND MANAGEMENT SCIENCES</div>
                  <div style="font-size: 0.75rem; color: #6b7280; margin-top: 0.1rem;">Solan, Himachal Pradesh, India - 173229 | Email: dean.ysaicds@shooliniuniversity.com</div>
                </div>

                <div style="display: flex; justify-content: space-between; font-size: 0.9rem; margin-bottom: 2.5rem;">
                  <div><strong>Ref:</strong> ${refNo}</div>
                  <div><strong>Date:</strong> ${formattedDateString}</div>
                </div>

                <div style="text-align: center; font-size: 1.2rem; font-weight: 800; text-decoration: underline; margin-bottom: 2.5rem; text-transform: uppercase;">
                  ${catTitle}
                </div>

                <div style="font-size: 1.05rem;">
                  ${customContentHtml}
                </div>

                <div style="display: flex; justify-content: space-between; margin-top: 5rem; font-size: 0.9rem; padding: 0 1rem; page-break-inside: avoid;">
                  <div style="text-align: center; width: 200px;">
                    <div style="border-top: 1px solid #9ca3af; margin-bottom: 0.4rem; padding-top: 0.25rem;"></div>
                    <strong>Research Supervisor</strong>
                    <div style="font-size: 0.8rem; color: #4b5563;">YSAICDS</div>
                  </div>
                  <div style="text-align: center; width: 200px;">
                    <div style="border-top: 1px solid #9ca3af; margin-bottom: 0.4rem; padding-top: 0.25rem;"></div>
                    <strong>Dean / Head of School</strong>
                    <div style="font-size: 0.8rem; color: #4b5563;">YSAICDS, Shoolini University</div>
                  </div>
                </div>
              </body>
              </html>
            `;

            printWindow.document.write(templateHtml);
            printWindow.document.close();
            setTimeout(() => printWindow.print(), 300);

            const docObj = {
              docId: refNo,
              name: `${CATEGORY_NAMES[category]}: ${scholar.name}`,
              category: 'Generated',
              docType: CATEGORY_NAMES[category],
              generatedFor: scholar.name,
              studentRegNo: scholar.regNo,
              uploadedBy: session.name,
              uploadDate: new Date().toISOString(),
              fileBase64: '',
              purpose: customContentHtml
            };

            await VaultDB.put('documents', docObj);
            await VaultDB.addLog(session.username, session.name, 'GENERATE_AUTOMATED_DOC', `Generated and customized ${category.toUpperCase()} document (${refNo}) for ${scholar.name}`);
            appController.showToast('Document generated in archive.', 'success');
            appController.navigateTo('templates');
          }
        } catch (err) {
          appController.showToast(err.message, 'danger');
        }
      };
    }
  }

  // Automation: Print other automated certificates (NOC, Character, Coursework, Office Order)
  static printAutomatedTemplate(type, refNo, student, purposeDetails) {
    const printWindow = window.open('', '_blank', 'width=800,height=900');
    if (!printWindow) {
      alert('Pop-up blocker is preventing document generation.');
      return;
    }

    let title = '';
    let letterContent = '';

    if (type === 'noc') {
      title = 'NO OBJECTION CERTIFICATE';
      letterContent = `
        This is to certify that <strong>Mr./Ms. ${student.name}</strong>, bearing registration number <strong>${student.regNo}</strong>${student.rollNo ? `, roll number <strong>${student.rollNo}</strong>` : ''}, is a bona-fide student of the <strong>${student.programme}</strong> programme (Batch: <strong>${student.batch}</strong>) at the Yogananda School of AI, Computer and Data Sciences, Shoolini University.
        <br><br>
        The department has <strong>No Objection</strong> to his/her participation in: <strong>${purposeDetails}</strong>.
        <br><br>
        We wish him/her academic success.
      `;
    } else if (type === 'character') {
      title = 'CHARACTER CERTIFICATE';
      letterContent = `
        This is to certify that <strong>Mr./Ms. ${student.name}</strong>, registration number <strong>${student.regNo}</strong>, has been a student of this school in the <strong>${student.programme}</strong> programme from Batch <strong>${student.batch}</strong>.
        <br><br>
        During his/her tenure at Shoolini University, he/she has maintained a satisfactory academic standing. To the best of our knowledge, his/her conduct has been exemplary, and he/she bears an excellent moral character.
        <br><br>
        <strong>Remarks/Conduct verification parameters:</strong> ${purposeDetails}
        <br><br>
        This certificate is being issued on his/her request.
      `;
    } else if (type === 'coursework') {
      title = 'COURSEWORK COMPLETION CERTIFICATE';
      letterContent = `
        This is to certify that <strong>Mr./Ms. ${student.name}</strong>, registration number <strong>${student.regNo}</strong>, is a research scholar enrolled in the PhD programme in <strong>${student.specialization || student.researchArea || 'Computer Science'}</strong> at the Yogananda School of AI, Computer & Data Sciences.
        <br><br>
        The scholar has successfully completed all necessary doctoral coursework credits prescribed by the Research Advisory Committee (RAC).
        <br><br>
        <strong>Coursework particulars & Grades:</strong> ${purposeDetails}
      `;
    } else {
      title = 'OFFICE ORDER';
      letterContent = `
        The Head of Department, Yogananda School of AI, Computer and Data Sciences hereby issues the following office order for the department directory:
        <br><br>
        <strong>Subject / Parameter details:</strong><br>
        ${purposeDetails}
        <br><br>
        <strong>Authorized for Recipient:</strong> ${student.name} (${student.regNo})
        <br><br>
        This order takes effect immediately.
      `;
    }

    const templateHtml = `
      <!DOCTYPE html>
      <html>
      <head>
        <title>${title} - ${refNo}</title>
        <style>
          @import url('https://fonts.googleapis.com/css2?family=Outfit:wght@400;500;600;700&display=swap');
          body {
            font-family: 'Outfit', sans-serif;
            padding: 3rem;
            color: #111827;
            line-height: 1.6;
            background-color: white;
          }
          .letterhead {
            text-align: center;
            border-bottom: 3px double #1e3a8a;
            padding-bottom: 1.5rem;
            margin-bottom: 3rem;
          }
          .university-name {
            font-size: 1.8rem;
            font-weight: 800;
            color: #1e3a8a;
            letter-spacing: 0.02em;
          }
          .school-name {
            font-size: 1.1rem;
            font-weight: 600;
            color: #d97706;
            margin-top: 0.25rem;
            text-transform: uppercase;
          }
          .address {
            font-size: 0.85rem;
            color: #6b7280;
            margin-top: 0.25rem;
          }
          .doc-title {
            text-align: center;
            font-size: 1.4rem;
            font-weight: 700;
            margin-bottom: 3rem;
            text-decoration: underline;
            color: #1e3a8a;
          }
          .meta-info {
            display: flex;
            justify-content: space-between;
            margin-bottom: 2rem;
            font-size: 0.95rem;
          }
          .body-content {
            text-align: justify;
            margin-bottom: 4rem;
            font-size: 1.1rem;
          }
          .footer-signs {
            display: flex;
            justify-content: space-between;
            margin-top: 5rem;
          }
          .sign-block {
            text-align: center;
            width: 200px;
          }
          .sign-line {
            border-top: 1px solid #111827;
            margin-bottom: 0.5rem;
          }
          @media print {
            body { padding: 1.5rem; }
            button { display: none; }
          }
          .no-print-bar {
            background-color: #f3f4f6;
            padding: 0.75rem 1.5rem;
            display: flex;
            justify-content: flex-end;
            margin-bottom: 2rem;
            border-radius: 8px;
            border: 1px solid #e5e7eb;
          }
          .print-btn {
            background-color: #1e3a8a;
            color: white;
            border: none;
            padding: 0.5rem 1rem;
            font-weight: bold;
            border-radius: 4px;
            cursor: pointer;
          }
        </style>
      </head>
      <body>
        <div class="no-print-bar">
          <button class="print-btn" onclick="window.print()">Print Document / Save PDF</button>
        </div>
        
        <div class="letterhead">
          <div class="university-name">SHOOLINI UNIVERSITY</div>
          <div class="school-name">Yogananda School of AI, Computer & Data Sciences</div>
          <div class="address">Post Box No. 9, Solan Oachghat Kumarhatti Highway, Solan, Himachal Pradesh 173229</div>
        </div>

        <div class="meta-info">
          <div><strong>Ref No:</strong> ${refNo}</div>
          <div><strong>Date:</strong> ${new Date().toLocaleDateString(undefined, { year: 'numeric', month: 'long', day: 'numeric' })}</div>
        </div>

        <div class="doc-title">${title}</div>

        <div class="body-content">
          ${letterContent}
        </div>

        <div class="footer-signs">
          <div class="sign-block">
            <div class="sign-line"></div>
            <strong>Prepared By</strong>
            <div style="font-size: 0.85rem; color: #4b5563;">Department Admin</div>
          </div>
          <div class="sign-block">
            <div class="sign-line"></div>
            <strong>Dean / Head of School</strong>
            <div style="font-size: 0.85rem; color: #4b5563;">YSAICDS, Shoolini University</div>
          </div>
        </div>
      </body>
      </html>
    `;

    printWindow.document.write(templateHtml);
    printWindow.document.close();
  }
}

window.openModal = UI.openModal;
window.closeModal = UI.closeModal;
