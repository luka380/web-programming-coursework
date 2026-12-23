import axios from 'axios';
import type { Post, Comment } from './types';

const api = axios.create({ baseURL: '/api' });

api.interceptors.request.use(config => {
    const token = localStorage.getItem('token');
    if (token) {
        config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
});

api.interceptors.response.use(undefined, error => Promise.reject(new Error(describeError(error))));

function describeError(error: unknown): string {
    if (!axios.isAxiosError(error)) return String(error);
    if (error.response) return error.response.data?.message || `Error ${error.response.status}`;
    if (error.request) return 'No connection with the server';
    return error.message;
}

export function errorMessage(error: unknown): string {
    return error instanceof Error ? error.message : String(error);
}

export async function login(username: string, password: string): Promise<string> {
    const response = await api.post<{ token: string }>('/login', { username, password });
    return response.data.token;
}

export async function getPosts(): Promise<Post[]> {
    const response = await api.get<Post[]>('/posts');
    return response.data;
}

export async function getPost(id: number): Promise<Post> {
    const response = await api.get<Post>(`/posts/${id}`);
    return response.data;
}

export async function createPost(post: { title: string; content: string }): Promise<Post> {
    const response = await api.post<Post>('/posts', post);
    return response.data;
}

export async function addComment(postId: number, content: string): Promise<Comment> {
    const response = await api.post<Comment>(`/posts/${postId}/comments`, { content });
    return response.data;
}
