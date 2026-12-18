import { APP_CONFIG } from '../app/core/config/app-config';

/** Configuration commune aux tests : l'API est servie par une gateway fictive. */
export const API = 'http://gateway/api';

export const configTest = {
  provide: APP_CONFIG,
  useValue: { apiUrl: API, oidc: { authority: 'http://idp', clientId: 'front' } },
};
