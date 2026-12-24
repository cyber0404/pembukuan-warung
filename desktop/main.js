const { app, BrowserWindow, Menu, dialog } = require('electron');
const path = require('path');
const http = require('http');
const fs = require('fs');

let mainWindow = null;
const SERVER_PORT = process.env.PORT || 5000;
const SERVER_URL = `http://127.0.0.1:${SERVER_PORT}`;

// Global Error Suppressor (Mencegah alert JavaScript Error modal)
process.on('uncaughtException', (err) => {
  console.error('[Desktop Error]', err);
  try {
    const logFile = path.join(app.getPath('userData'), 'desktop-server.log');
    fs.appendFileSync(logFile, `[${new Date().toISOString()}] [ERR] ${err.stack || err.message}\n`);
  } catch(e){}
});

process.on('unhandledRejection', (reason) => {
  console.error('[Desktop Rejection]', reason);
});

// Helper: Check if backend server is responsive
function pingServer(callback) {
  const req = http.get(SERVER_URL, (res) => {
    callback(true);
  });
  req.on('error', () => {
    callback(false);
  });
  req.setTimeout(600, () => {
    req.destroy();
    callback(false);
  });
}

// Start backend Express server in-process
function startBackendServer() {
  pingServer((isRunning) => {
    if (!isRunning) {
      try {
        require('../src/server.js');
      } catch (err) {
        console.error('[Desktop] Server start note:', err.message);
      }
    }
  });

  // Pasang updater callback jika tersedia
  try {
    const updater = require('../src/updater');
    updater.setRestartCallback(() => {
      if (mainWindow) {
        dialog.showMessageBox(mainWindow, {
          type: 'info',
          title: '✅ Pembaruan Berhasil!',
          message: 'Aplikasi berhasil diperbarui ke versi terbaru!',
          detail: 'Aplikasi akan dimuat ulang secara otomatis sekarang.\nDatabase dan data toko Anda 100% aman.',
          buttons: ['OK, Muat Ulang']
        }).then(() => {
          mainWindow.loadURL(SERVER_URL);
        });
      }
    });
  } catch(e){}
}

function createWindow() {
  const iconPath = path.join(__dirname, 'icon.png');

  mainWindow = new BrowserWindow({
    width: 1280,
    height: 800,
    minWidth: 960,
    minHeight: 600,
    title: 'POS Kasir Pintar UMKM',
    icon: iconPath,
    show: true,
    autoHideMenuBar: false,
    webPreferences: {
      nodeIntegration: false,
      contextIsolation: true,
      spellcheck: false
    }
  });

  // Tampilkan halaman loading elegan sementara server booting
  const loadingHtml = `
    <!DOCTYPE html>
    <html>
    <head>
      <meta charset="utf-8">
      <title>POS Kasir Pintar UMKM</title>
      <style>
        body { margin: 0; background: #0f172a; color: #f8fafc; font-family: sans-serif; display: flex; align-items: center; justify-content: center; height: 100vh; flex-direction: column; }
        .spinner { width: 48px; height: 48px; border: 4px solid #334155; border-top-color: #10b981; border-radius: 50%; animation: spin 0.8s linear infinite; margin-bottom: 20px; }
        @keyframes spin { to { transform: rotate(360deg); } }
        h2 { margin: 0 0 8px 0; font-size: 20px; font-weight: 700; color: #10b981; }
        p { margin: 0; font-size: 13px; color: #94a3b8; }
      </style>
    </head>
    <body>
      <div class="spinner"></div>
      <h2>POS Kasir Pintar UMKM</h2>
      <p>Memuat sistem kasir &amp; database...</p><p>Created by Cyber004</p>
    </body>
    </html>
  `;
  mainWindow.loadURL('data:text/html;charset=utf-8,' + encodeURIComponent(loadingHtml));

  // Loop ping & muat URL utama begitu server siap
  let attempts = 0;
  const timer = setInterval(() => {
    attempts++;
    pingServer((ready) => {
      if (ready) {
        clearInterval(timer);
        if (mainWindow) {
          mainWindow.loadURL(SERVER_URL);
        }
      } else if (attempts > 30) {
        clearInterval(timer);
        if (mainWindow) {
          mainWindow.loadURL(SERVER_URL);
        }
      }
    });
  }, 300);

  // Application Menu
  const menuTemplate = [
    {
      label: 'Aplikasi',
      submenu: [
        { label: 'Layar Utama (Kasir)', click: () => mainWindow.loadURL(SERVER_URL) },
        { type: 'separator' },
        { label: 'Keluar', role: 'quit', accelerator: 'Ctrl+Q' }
      ]
    },
    {
      label: 'Tampilan',
      submenu: [
        { label: 'Muat Ulang (Reload)', role: 'reload', accelerator: 'Ctrl+R' },
        { label: 'Paksa Muat Ulang', role: 'forceReload', accelerator: 'Ctrl+Shift+R' },
        { type: 'separator' },
        { label: 'Layar Penuh (Fullscreen)', role: 'togglefullscreen', accelerator: 'F11' },
        { type: 'separator' },
        { label: 'Perbesar', role: 'zoomIn', accelerator: 'Ctrl+=' },
        { label: 'Perkecil', role: 'zoomOut', accelerator: 'Ctrl+-' },
        { label: 'Ukuran Normal', role: 'resetZoom', accelerator: 'Ctrl+0' }
      ]
    },
    {
      label: 'Bantuan',
      submenu: [
        {
          label: '🔄 Cek & Update dari GitHub',
          accelerator: 'Ctrl+Shift+U',
          click: () => {
            if (mainWindow) {
              mainWindow.webContents.executeJavaScript(`
                (function() {
                  if (typeof switchTab === 'function') {
                    switchTab('settings');
                    setTimeout(() => {
                      const updateBtn = document.getElementById('btn-check-update');
                      if (updateBtn) {
                        updateBtn.scrollIntoView({ behavior: 'smooth', block: 'center' });
                        if (typeof checkSystemUpdate === 'function') {
                          checkSystemUpdate(true);
                        } else {
                          updateBtn.click();
                        }
                      }
                    }, 400);
                  }
                })();
              `).catch((e) => {
                console.error('[Menu Update]', e);
              });
            }
          }
        },
        { type: 'separator' },
        {
          label: 'Tentang POS Kasir',
          click: () => {
            let versionText = 'v1.0.0';
            try {
              const vPath = path.join(__dirname, '..', 'version.txt');
              if (fs.existsSync(vPath)) {
                versionText = 'v' + fs.readFileSync(vPath, 'utf8').split('\n')[0].trim().replace(/^v/i, '');
              }
            } catch(e) {}

            dialog.showMessageBox(mainWindow, {
              type: 'info',
              title: 'Tentang POS Kasir Pintar',
              message: `POS Kasir Pintar UMKM ${versionText}`,
              detail: 'Sistem Kasir Point of Sale Terpusat, Modern & Multi-Platform.\nSupport: Windows Desktop (.exe), Linux Server, dan Mobile PWA.\n\nUpdate otomatis tersedia via menu Bantuan > Cek Update dari GitHub.\n\nCreated by Cyber004',
              buttons: ['OK']
            });
          }
        },
        { type: 'separator' },
        { label: 'Developer Tools', role: 'toggleDevTools', accelerator: 'Ctrl+Shift+I' }
      ]
    }
  ];

  const menu = Menu.buildFromTemplate(menuTemplate);
  Menu.setApplicationMenu(menu);

  mainWindow.on('closed', () => {
    mainWindow = null;
  });
}

// App lifecycle
app.whenReady().then(() => {
  startBackendServer();
  createWindow();

  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') {
    app.quit();
  }
});



