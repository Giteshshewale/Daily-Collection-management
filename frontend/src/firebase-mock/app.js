const dummyApp = {
  name: '[DEFAULT]',
  options: {},
  automaticDataCollectionEnabled: false
};

const apps = [dummyApp];

export function initializeApp(config, name) {
  if (name) {
    const existing = apps.find(a => a.name === name);
    if (existing) return existing;
    const newApp = { name, options: config };
    apps.push(newApp);
    return newApp;
  }
  return dummyApp;
}

export function getApps() {
  return apps;
}

export function getApp(name) {
  if (!name) return dummyApp;
  const app = apps.find(a => a.name === name);
  if (!app) throw new Error(`Firebase app named ${name} not found`);
  return app;
}

export function deleteApp(app) {
  const index = apps.indexOf(app);
  if (index > -1) {
    apps.splice(index, 1);
  }
  return Promise.resolve();
}

export default dummyApp;
