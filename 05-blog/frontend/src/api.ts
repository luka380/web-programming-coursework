import type { Post, Comment } from './types';

let onSessionExpired: () => void = () => {};

/** Sets what happens when the server no longer accepts the saved token. */
export function setSessionExpiredHandler(handler: () => void) {
    onSessionExpired = handler;
}

async function request<T>(path: string, body?: unknown): Promise<T> {
    const headers = new Headers();
    const token = localStorage.getItem('token');
    if (token) headers.set('Authorization', `Bearer ${token}`);
    if (body !== undefined) headers.set('Content-Type', 'application/json');

    let response: Response;
    try {
        response = await fetch(`/api${path}`, {
            method: body === undefined ? 'GET' : 'POST',
            headers,
            body: JSON.stringify(body),
        });
    } catch {
        throw new Error('No connection with the server');
    }
    if (!response.ok) {
        // Without a token, 401 means that the login itself failed.
        if (response.status === 401 && token) onSessionExpired();
        const error = await response.json().catch(() => null) as { message?: string } | null;
        throw new Error(error?.message || `Error ${response.status}`);
    }
    return response.json() as Promise<T>;
}

export function errorMessage(error: unknown): string {
    return error instanceof Error ? error.message : String(error);
}

export async function login(username: string, password: string): Promise<string> {
    const { token } = await request<{ token: string }>('/login', { username, password });
    return token;
}

export function getPosts(): Promise<Post[]> {
    return request('/posts');
}

export function getPost(id: number): Promise<Post> {
    return request(`/posts/${id}`);
}

export function createPost(post: { title: string; content: string }): Promise<Post> {
    return request('/posts', post);
}

export function addComment(postId: number, content: string): Promise<Comment> {
    return request(`/posts/${postId}/comments`, { content });
}
