// YSAICDS Vault - Private Supabase Storage Engine (Bucket: ysaicds-vault-documents)
import { ensureSupabaseClient } from './supabase.js?v=1';

export const STORAGE_BUCKET = 'ysaicds-vault-documents';
export const STORAGE_REF_PREFIX = `sb://${STORAGE_BUCKET}/`;

export class VaultStorage {
  static isStorageRef(val) {
    return typeof val === 'string' && val.startsWith(STORAGE_REF_PREFIX);
  }

  static extractPath(refOrPath) {
    if (!refOrPath || typeof refOrPath !== 'string') return '';
    return refOrPath.startsWith(STORAGE_REF_PREFIX)
      ? refOrPath.slice(STORAGE_REF_PREFIX.length)
      : refOrPath.replace(/^\/+/, '');
  }

  static sanitizeSegment(name, fallback = 'file') {
    const cleaned = String(name || fallback)
      .trim()
      .replace(/[^a-zA-Z0-9._-]+/g, '_')
      .replace(/^_+|_+$/g, '');
    return cleaned || fallback;
  }

  static normalizeBase64DataUrl(fileData) {
    if (!fileData || typeof fileData !== 'string') return '';
    if (fileData.startsWith('data:')) return fileData;
    if (fileData.startsWith('JVBERi')) return 'data:application/pdf;base64,' + fileData;
    if (fileData.startsWith('iVBORw0KGgo')) return 'data:image/png;base64,' + fileData;
    if (fileData.startsWith('/9j/')) return 'data:image/jpeg;base64,' + fileData;
    if (fileData.startsWith('UEsDB')) return 'data:application/vnd.openxmlformats-officedocument.wordprocessingml.document;base64,' + fileData;
    return 'application/octet-stream';
  }

  static dataURLtoBlob(dataurl) {
    if (!dataurl || typeof dataurl !== 'string') return null;
    const normalized = dataurl.startsWith('data:') ? dataurl : this.normalizeBase64DataUrl(dataurl);
    if (!normalized.startsWith('data:')) return null;

    let mime = 'application/pdf';
    const parts = normalized.split(',');
    const mimeMatch = parts[0].match(/:(.*?);/);
    if (mimeMatch) mime = mimeMatch[1];
    const base64Part = parts[1] || '';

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

  static blobToDataURL(blob) {
    return new Promise((resolve, reject) => {
      if (!blob) {
        resolve('');
        return;
      }
      if (typeof FileReader !== 'undefined') {
        const reader = new FileReader();
        reader.onload = () => resolve(reader.result);
        reader.onerror = (err) => reject(err);
        reader.readAsDataURL(blob);
      } else {
        blob.arrayBuffer().then((buf) => {
          const b64 = Buffer.from(buf).toString('base64');
          resolve(`data:${blob.type || 'application/octet-stream'};base64,${b64}`);
        }).catch(reject);
      }
    });
  }

  // Upload a File, Blob, or Base64 string to private Supabase Storage
  static async uploadFile(storagePath, fileOrBase64, explicitMimeType = '') {
    if (!fileOrBase64) return '';
    if (this.isStorageRef(fileOrBase64)) return fileOrBase64;

    let blob = null;
    if (typeof Blob !== 'undefined' && fileOrBase64 instanceof Blob) {
      blob = fileOrBase64;
    } else if (typeof fileOrBase64 === 'string') {
      blob = this.dataURLtoBlob(fileOrBase64);
    }

    if (!blob) {
      throw new Error('Invalid file payload for cloud storage upload.');
    }

    const cleanPath = storagePath
      .split('/')
      .filter(Boolean)
      .map(seg => this.sanitizeSegment(seg))
      .join('/');

    const supabase = await ensureSupabaseClient();
    const contentType = explicitMimeType || blob.type || 'application/octet-stream';
    const { data, error } = await supabase.storage
      .from(STORAGE_BUCKET)
      .upload(cleanPath, blob, { upsert: true, contentType });

    if (error) {
      throw new Error(`Cloud storage upload failed: ${error.message}`);
    }

    return `${STORAGE_REF_PREFIX}${data.path || cleanPath}`;
  }

  // Download authenticated file Blob from private Supabase Storage
  static async downloadBlob(refOrPath) {
    const path = this.extractPath(refOrPath);
    if (!path) throw new Error('Invalid storage path.');

    const supabase = await ensureSupabaseClient();
    const { data, error } = await supabase.storage
      .from(STORAGE_BUCKET)
      .download(path);

    if (error) {
      throw new Error(`Unable to fetch document from cloud storage: ${error.message}`);
    }
    return data;
  }

  // Generate short-lived signed URL for authenticated preview/download
  static async getSignedUrl(refOrPath, expiresInSeconds = 3600) {
    const path = this.extractPath(refOrPath);
    if (!path) throw new Error('Invalid storage path.');

    const supabase = await ensureSupabaseClient();
    const { data, error } = await supabase.storage
      .from(STORAGE_BUCKET)
      .createSignedUrl(path, expiresInSeconds);

    if (error || !data?.signedUrl) {
      throw new Error(`Unable to create secure download link: ${error?.message || 'Unknown error'}`);
    }
    return data.signedUrl;
  }

  // Resolve either a Supabase storage ref or inline data/base64 string into a Blob
  static async resolveToBlob(refOrData) {
    if (!refOrData) return null;
    if (this.isStorageRef(refOrData)) {
      return await this.downloadBlob(refOrData);
    }
    return this.dataURLtoBlob(refOrData);
  }

  // Resolve either a Supabase storage ref or inline base64 string into a data: URL
  static async resolveToDataUrl(refOrData) {
    if (!refOrData) return '';
    if (this.isStorageRef(refOrData)) {
      const blob = await this.downloadBlob(refOrData);
      return await this.blobToDataURL(blob);
    }
    return this.normalizeBase64DataUrl(refOrData);
  }

  // Delete object from private Supabase Storage
  static async deleteFile(refOrPath) {
    if (!refOrPath) return false;
    if (!this.isStorageRef(refOrPath) && String(refOrPath).startsWith('data:')) return false;

    const path = this.extractPath(refOrPath);
    if (!path) return false;

    try {
      const supabase = await ensureSupabaseClient();
      const { error } = await supabase.storage
        .from(STORAGE_BUCKET)
        .remove([path]);
      if (error) {
        console.warn('Storage delete warning:', error.message);
        return false;
      }
      return true;
    } catch (err) {
      console.warn('Storage delete skipped:', err?.message || err);
      return false;
    }
  }

  // Recursively find any Supabase Storage references embedded in a JSON record
  static collectStorageRefs(node, seen = new Set()) {
    if (!node) return [];
    if (typeof node === 'string') {
      if (this.isStorageRef(node)) seen.add(node);
    } else if (Array.isArray(node)) {
      node.forEach(item => this.collectStorageRefs(item, seen));
    } else if (typeof node === 'object') {
      Object.values(node).forEach(val => this.collectStorageRefs(val, seen));
    }
    return Array.from(seen);
  }
}
