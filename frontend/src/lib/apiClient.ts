import type { ApiErrorResponse, ApiResponse } from '../types/api';
import { supabase } from './supabase';

export const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL as string | undefined) || '/api';

export class ApiClientError extends Error {
  status: number;
  code: string;
  fieldErrors?: Record<string, string>;

  constructor(status: number, code: string, message: string, fieldErrors?: Record<string, string>) {
    super(message);
    this.status = status;
    this.code = code;
    this.fieldErrors = fieldErrors;
  }
}

export async function getAccessToken(): Promise<string | null> {
  if (!supabase) return null;
  const { data } = await supabase.auth.getSession();
  return data.session?.access_token ?? null;
}

export async function apiRequest<T>(
  path: string,
  options: RequestInit & { auth?: boolean } = {}
): Promise<ApiResponse<T>> {
  const { auth = true, headers: customHeaders, ...rest } = options;
  const headers = new Headers(customHeaders);

  if (!(rest.body instanceof FormData) && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }

  if (auth) {
    const token = await getAccessToken();
    if (token) {
      headers.set('Authorization', `Bearer ${token}`);
    }
  }

  const url = path.startsWith('http') ? path : `${API_BASE_URL}${path.startsWith('/') ? path : `/${path}`}`;
  const response = await fetch(url, { ...rest, headers });

  if (!response.ok) {
    let errBody: ApiErrorResponse | null = null;
    try {
      errBody = (await response.json()) as ApiErrorResponse;
    } catch {
      // ignore non-json
    }
    throw new ApiClientError(
      response.status,
      errBody?.code || 'HTTP_ERROR',
      errBody?.message || `Request failed with status ${response.status}`,
      errBody?.fieldErrors
    );
  }

  return (await response.json()) as ApiResponse<T>;
}

export async function fetchAuthorizedBlobUrl(apiRelativePath: string): Promise<string> {
  const token = await getAccessToken();
  const url = apiRelativePath.startsWith('/api')
    ? `${API_BASE_URL}${apiRelativePath.slice(4)}`
    : `${API_BASE_URL}${apiRelativePath}`;

  const res = await fetch(url, {
    headers: token ? { Authorization: `Bearer ${token}` } : {},
  });
  if (!res.ok) {
    throw new ApiClientError(res.status, 'MEDIA_FETCH_FAILED', 'Unable to load protected media.');
  }
  const blob = await res.blob();
  return URL.createObjectURL(blob);
}
