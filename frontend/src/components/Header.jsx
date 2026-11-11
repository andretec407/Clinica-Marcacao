/* =====================================================
   1. IMPORTAÇÕES
   ===================================================== */

// NavLink: cria links de navegação que identificam
// automaticamente quando uma rota está ativa.

// Link: cria links entre páginas sem recarregar o navegador.

// useNavigate: permite navegar entre páginas através
// de funções JavaScript.

import { NavLink, Link, useNavigate } from "react-router-dom";

// Importa o contexto de autenticação.
// Permite acessar os dados do usuário e a função de logout.
import { useAuth } from "../context/AuthContext";

/* =====================================================
   2. NOMES DOS PERFIS DE USUÁRIO
   ===================================================== */

// Traduz os nomes internos dos perfis do banco/API
// para nomes mais amigáveis na interface.

const roleNames = {
    PACIENTE: "Paciente",
    ATENDENTE: "Atendente",
};

/* =====================================================
   3. COMPONENTE HEADER
   ===================================================== */

// Componente responsável pelo cabeçalho do Nassau.

export function Header() {
    // Recupera do contexto de autenticação:
    // user: informações do usuário logado.
    // logout: função que encerra a sessão.
    const { user, logout } = useAuth();

    // Cria a função de navegação entre páginas.
    const navigate = useNavigate();

    /* =====================================================
     4. ESTRUTURA VISUAL DO CABEÇALHO
     ===================================================== */

    return (
        // Cabeçalho principal.
        // A classe topbar recebe os estilos do App.css.
        <header className="topbar">
            {/* Container que organiza os elementos do cabeçalho */}
            <div className="topbar-inner">
                {/* =============================================
            5. LOGOTIPO DO SISTEMA
            ============================================= */}

                {/*
          Link direciona o usuário para a página inicial.
          to="/" representa a rota principal.
        */}

                <Link to="/" className="brand">
                    <span>
                        nassau<strong>Tickets</strong>
                    </span>
                </Link>

                {/* =============================================
            6. MENU DE NAVEGAÇÃO
            ============================================= */}

                <nav className="nav">
                    {/* Link para o painel de senhas */}
                    <NavLink to="/painel">Painel</NavLink>

                    {/* Link para o totem de autoatendimento */}
                    <NavLink to="/totem">Totem</NavLink>

                    {/* ===========================================
              7. MENU EXCLUSIVO DO PACIENTE
              =========================================== */}

                    {/*
            user?.role === 'PACIENTE'

            Verifica se existe um usuário e se seu perfil
            é PACIENTE.

            Se a condição for verdadeira, mostra o link
            Minha área.

            O operador ?. evita erro quando user é null.
          */}

                    {user?.role === "PACIENTE" && (
                        <NavLink to="/paciente">Minha área</NavLink>
                    )}

                    {/* ===========================================
              8. MENU EXCLUSIVO DO ATENDENTE
              =========================================== */}

                    {/*
            Verifica se o usuário possui perfil ATENDENTE.

            Se verdadeiro, apresenta um conjunto de links
            específicos para os funcionários.
          */}

                    {user?.role === "ATENDENTE" && (
                        <>
                            {/* Acesso ao fluxo clínico */}
                            <NavLink to="/fluxo">Fluxo clínico</NavLink>

                            {/* Acesso ao gerenciamento de senhas */}
                            <NavLink to="/atendimento">Senhas</NavLink>

                            {/* Acesso aos relatórios */}
                            <NavLink to="/relatorios">Relatórios</NavLink>

                            {/* Acesso ao gerenciamento de usuários */}
                            <NavLink to="/usuarios">Usuários</NavLink>
                        </>
                    )}
                </nav>

                {/* =============================================
            9. ÁREA DE IDENTIFICAÇÃO DO USUÁRIO
            ============================================= */}

                <div className="user-area">
                    {/*
            Verifica se existe um usuário autenticado.

            Se existir, mostra seu nome, perfil e botão Sair.
          */}

                    {user ? (
                        <>
                            {/* =======================================
                  10. USUÁRIO AUTENTICADO
                  ======================================= */}

                            <span>
                                {user.name} ·{" "}
                                {roleNames[user.role] || user.role}
                            </span>

                            {/* Botão para encerrar a sessão */}
                            <button
                                onClick={() => {
                                    // Executa a função de logout.
                                    // Geralmente remove os dados da sessão
                                    // e o token de autenticação.

                                    logout();

                                    // Redireciona o usuário para o login.
                                    navigate("/login");
                                }}
                            >
                                Sair
                            </button>
                        </>
                    ) : (
                        <>
                            {/* =======================================
                  11. USUÁRIO NÃO AUTENTICADO
                  ======================================= */}

                            {/* Link para a área de acesso do paciente */}
                            <Link to="/login">Área do paciente</Link>

                            {/* Botão de entrada no sistema */}
                            <Link className="btn small" to="/login">
                                Entrar
                            </Link>
                        </>
                    )}
                </div>
            </div>
        </header>
    );
}
