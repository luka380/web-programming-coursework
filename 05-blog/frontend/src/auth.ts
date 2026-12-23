import { createContext, useContext } from 'react';

interface AuthContextProps {
    user: string;
    /** Why the user has to log in again, or an empty string. */
    notice: string;
    login: (username: string, token: string) => void;
    logout: () => void;
}

export const AuthContext = createContext<AuthContextProps | null>(null);

export function useAuth(): AuthContextProps {
    const auth = useContext(AuthContext);
    if (!auth) throw new Error('useAuth needs an AuthProvider');
    return auth;
}
