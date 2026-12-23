import { cleanup, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, expect, test, vi } from 'vitest';
import App from './App';
import type { Post } from './types';

let posts: Post[];
let tokenIsValid: boolean;

/** Answers like the real API, but keeps the posts in this file. */
async function fakeApi(path: string, init: RequestInit): Promise<Response> {
    const body = init.body ? JSON.parse(String(init.body)) : undefined;
    if (path === '/api/login') {
        return body.password === 'correct horse'
            ? Response.json({ token: 'valid-token' })
            : Response.json({ message: 'Invalid credentials' }, { status: 401 });
    }
    if (!tokenIsValid || (init.headers as Headers).get('Authorization') !== 'Bearer valid-token') {
        return Response.json({ message: 'Session is invalid or has expired' }, { status: 401 });
    }
    const date = '2026-01-02T10:00:00Z';
    if (path === '/api/posts' && body) {
        const post = { id: posts.length + 1, author: 'ana', ...body, date, comments: [] };
        posts.unshift(post);
        return Response.json(post);
    }
    if (path === '/api/posts') return Response.json(posts);

    const post = posts.find(p => path.startsWith(`/api/posts/${p.id}`));
    if (!post) return Response.json({ message: 'Post not found' }, { status: 404 });
    if (!body) return Response.json(post);
    const comment = { id: 1, postId: post.id, author: 'ana', ...body, date };
    post.comments.push(comment);
    return Response.json(comment);
}

beforeEach(() => {
    posts = [];
    tokenIsValid = true;
    localStorage.clear();
    vi.stubGlobal('fetch', vi.fn(fakeApi));
});

afterEach(cleanup);

async function login(password = 'correct horse') {
    await userEvent.type(screen.getByLabelText('Username'), 'ana');
    await userEvent.type(screen.getByLabelText('Password'), password);
    await userEvent.click(screen.getByRole('button', { name: 'Login' }));
}

test('shows why a login failed', async () => {
    render(<App />);
    await login('wrong');

    expect((await screen.findByRole('alert')).textContent).toBe('Invalid credentials');
    expect(localStorage.getItem('token')).toBeNull();
});

test('a user logs in, writes a post, comments on it and logs out', async () => {
    render(<App />);
    await login();
    await screen.findByText('No posts yet.');

    await userEvent.click(screen.getByRole('button', { name: '+ New Post' }));
    await userEvent.type(screen.getByLabelText('Post Title'), 'My title');
    await userEvent.type(screen.getByLabelText('Post text'), '<b>Text</b>');
    await userEvent.click(screen.getByRole('button', { name: 'Post' }));

    await userEvent.click(await screen.findByText('My title'));
    await screen.findByText('No comments yet.');
    // The text is shown as written, not as HTML.
    screen.getByText('<b>Text</b>');
    await userEvent.type(screen.getByLabelText('Your Comment'), 'Nice post');
    await userEvent.click(screen.getByRole('button', { name: 'Comment' }));
    await screen.findByText('Nice post');

    await userEvent.click(screen.getByRole('button', { name: 'Log out' }));
    screen.getByRole('button', { name: 'Login' });
    expect(localStorage.length).toBe(0);
});

test('asks to log in again when the session has expired', async () => {
    localStorage.setItem('user', 'ana');
    localStorage.setItem('token', 'valid-token');
    tokenIsValid = false;
    render(<App />);

    expect((await screen.findByRole('alert')).textContent).toBe('Your session has expired. Please log in again.');
    expect(localStorage.length).toBe(0);
});

test('shows an error instead of an empty list when the server is down', async () => {
    localStorage.setItem('user', 'ana');
    localStorage.setItem('token', 'valid-token');
    vi.stubGlobal('fetch', vi.fn(() => Promise.reject(new TypeError('Failed to fetch'))));
    render(<App />);

    expect((await screen.findByRole('alert')).textContent).toBe('No connection with the server');
    expect(screen.queryByText('No posts yet.')).toBeNull();
});
