import { useEffect, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { useAuth } from "../context/AuthContext";
import { NOTICE_KEY } from "../context/AuthContext";
import { ErrorAlert } from "../components/ErrorAlert";
import "./Login.css";

const roleLabels = {
    PACIENTE: "Paciente",
    ATENDENTE: "Atendente",
};

export function Login() {
    const { login } = useAuth();
    const navigate = useNavigate();
    const [email, setEmail] = useState("");
    const [password, setPassword] = useState("");
    const [error, setError] = useState("");
    const [busy, setBusy] = useState(false);
    // Aviso de sessão expirada (definido quando a API responde 401).
    const [notice] = useState(() => sessionStorage.getItem(NOTICE_KEY) || "");

    useEffect(() => {
        sessionStorage.removeItem(NOTICE_KEY);
    }, []);

    async function enter(userEmail, userPassword) {
        setError("");
        setBusy(true);

        try {
            const user = await login(userEmail, userPassword);
            navigate(user.role === "PACIENTE" ? "/paciente" : "/atendimento");
        } catch (problem) {
            setError(problem.message);
        } finally {
            setBusy(false);
        }
    }

    async function submit(event) {
        event.preventDefault();
        await enter(email, password);
    }

    return (
        <div className="container narrow">
            <div className="login-layout">
                <form className="panel form" onSubmit={submit}>
                    <span className="eyebrow">ACESSO AO LABORATÓRIO</span>
                    <h1>Entrar na sua conta</h1>
                    <p>Paciente ou atendente.</p>

                    {notice && !error && <div className="alert">{notice}</div>}
                    <ErrorAlert message={error} />

                    <label>
                        E-mail
                        <input
                            value={email}
                            onChange={(event) => setEmail(event.target.value)}
                            type="email"
                            autoComplete="username"
                            required
                        />
                    </label>

                    <label>
                        Senha
                        <input
                            value={password}
                            onChange={(event) =>
                                setPassword(event.target.value)
                            }
                            type="password"
                            autoComplete="current-password"
                            required
                        />
                    </label>

                    <button
                        className="btn primary"
                        type="submit"
                        disabled={busy}
                    >
                        {busy ? "Entrando…" : "Entrar"}
                    </button>

                    <p className="login-register">
                        É paciente novo?{" "}
                        <Link to="/cadastro-paciente">Criar cadastro</Link>
                    </p>
                </form>
            </div>
        </div>
    );
}
