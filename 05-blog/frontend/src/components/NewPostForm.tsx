import React, { useState } from 'react';
import { createPost, errorMessage } from '../api';

interface Props {
    onDone: () => void;
}

const NewPostForm: React.FC<Props> = ({ onDone }) => {
    const [title, setTitle] = useState('');
    const [content, setContent] = useState('');
    const [sending, setSending] = useState(false);
    const [error, setError] = useState('');

    const handleSubmit = async (e: React.FormEvent) => {
        e.preventDefault();
        setError("");
        setSending(true);
        try {
            await createPost({ title, content });
            onDone();
        } catch (err) {
            setError(errorMessage(err));
            setSending(false);
        }
    };

    return (
        <form onSubmit={handleSubmit}
              style={{
                  maxWidth: 600,
                  margin: '32px auto',
                  background: '#f7fafd',
                  border: '1.5px solid #e2e4ec',
                  borderRadius: 12,
                  boxShadow: '0 2px 10px rgba(40,42,60,0.08)',
                  padding: '24px 20px'
              }}>
            <h2 style={{ color: '#2054e7', margin: '0 0 18px 0', textAlign: 'center' }}>Add a New Post</h2>
            {error && <div role="alert" style={{ color: "red", marginBottom: 8 }}>{error}</div>}
            <input
                type="text"
                placeholder="Post Title"
                aria-label="Post Title"
                value={title}
                maxLength={100}
                required
                style={{ width: "100%", marginBottom: 14 }}
                onChange={e => setTitle(e.target.value)}
            />
            <textarea
                placeholder="Write your post here..."
                aria-label="Post text"
                value={content}
                required
                maxLength={5000}
                rows={7}
                style={{
                    width: '100%',
                    resize: 'vertical',
                    marginBottom: 12,
                    fontSize: '1.08em',
                }}
                onChange={e => setContent(e.target.value)}
            />
            <div style={{ display: 'flex', gap: 12, justifyContent: 'flex-end' }}>
                <button type="button" className="btn" style={{ background: '#d5d6e2', color: '#233' }} disabled={sending} onClick={onDone}>
                    Cancel
                </button>
                <button type="submit" className="btn" style={{ minWidth: 120 }} disabled={sending}>
                    {sending ? "Posting..." : "Post"}
                </button>
            </div>
        </form>
    );
};

export default NewPostForm;
