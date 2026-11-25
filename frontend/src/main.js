import { createApp } from "vue";
import { createRouter, createWebHistory } from "vue-router";
import Users from "./views/Users.vue";
import App from "./App.vue";
import Login from "./views/Login.vue";
import ChangePassword from "./views/ChangePassword.vue";
import Dashboard from "./views/Dashboard.vue";
import RequestList from "./views/RequestList.vue";
import RequestForm from "./views/RequestForm.vue";
import RequestDetail from "./views/RequestDetail.vue";
import { session, loadSession } from "./api";
import "./style.css";
const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: "/users", component: Users },
    { path: "/login", component: Login },
    { path: "/change-password", component: ChangePassword },
    { path: "/", component: Dashboard },
    { path: "/requests", component: RequestList },
    { path: "/requests/new", component: RequestForm },
    { path: "/requests/:id/edit", component: RequestForm },
    { path: "/requests/:id", component: RequestDetail },
    { path: "/:pathMatch(.*)*", redirect: "/" },
  ],
});
router.beforeEach(async (to) => {
  if (!session.loaded) await loadSession();
  if (!session.user && to.path !== "/login") return "/login";
  if (session.user?.mustChangePassword && to.path !== "/change-password")
    return "/change-password";
  if (session.user && to.path === "/login") return "/";
  if (to.path === "/users" && session.user?.role !== "ADMIN") return "/";
  if (
    (to.path === "/requests/new" || to.path.endsWith("/edit")) &&
    session.user?.role === "DEVELOPER"
  )
    return "/requests";
});
createApp(App).use(router).mount("#app");
