module.exports = {
  apps: [
    {
      name: "pembukuan-warung",
      script: "./src/server.js",
      instances: 1, // SQLite cocok dengan 1 instance (fork mode) untuk menghindari isu locking database pada concurrent writes
      exec_mode: "fork",
      watch: false,
      env: {
        NODE_ENV: "production",
        PORT: 5000,
        HOST: "0.0.0.0",
        POS_RESTART_ON_UPDATE: "1"
      }
    }
  ]
};
