import React, { useCallback, useEffect, useState } from 'react';
import { setSessionExpiredHandler } from '../api';
import { AuthContext } from '../auth';

const AuthProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
    const [user, setUser] = useState(localStorage.getItem('user') || '');
    const [notice, setNotice] = useState('');

    const login = (username: string, token: string) => {
        localStorage.setItem('user', username);
        localStorage.setItem('token', token);
        setNotice('');
        setUser(username);
    };

    const logout = useCallback(() => {
        localStorage.removeItem('user');
        localStorage.removeItem('token');
        setUser('');
    }, []);

    useEffect(() => {
        setSessionExpiredHandler(() => {
            logout();
            setNotice('Your session has expired. Please log in again.');
        });
    }, [logout]);

    return (
        <AuthContext.Provider value={{ user, notice, login, logout }}>
            {children}
        </AuthContext.Provider>
    );
};

export default AuthProvider;
