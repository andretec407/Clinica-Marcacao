# Limpeza do repositório (fazer uma vez)

O roteiro exige **um único repositório** com a AV1 evoluindo para a AV2. A raiz ainda tem restos da AV1 antiga e arquivos soltos.

1. Confirme que a tag da AV1 existe, pois ela guarda a versão antiga: `git tag` deve listar `entrega-av1`. Se não existir, crie-a no commit entregue: `git tag entrega-av1 <commit>` e `git push origin entrega-av1`.
2. Remova os arquivos soltos da raiz:

```powershell
git rm -r lab-atendimento PROJETO_AGENDAMENTO_DE_CONSULTA src public index.html package.json package-lock.json vite.config.js eslint.config.js
```

3. Depois de testar o `backend-spring/`, remova o back-end Node antigo (ele tem senha padrão do MySQL escrita em `db.js`):

```powershell
git rm -r backend
```

4. Se o `.env` com a senha antiga já foi commitado em algum momento, troque a senha do MySQL e o `JWT_SECRET`; apagar o arquivo não apaga o histórico.
5. Crie a tag da entrega: `git tag entrega-av2` e `git push origin entrega-av2`.
