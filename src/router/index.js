import { createRouter, createWebHistory } from 'vue-router'
import { getToken, getUser, isPatientRole, isDoctorRole } from '@/stores/session'

const routes = [
  {
    path: '/',
    redirect: () => (getToken() ? '/role-select' : '/login'),
  },
  {
    path: '/redirect-home',
    redirect: '/role-select',
  },
  {
    path: '/role-select',
    name: 'role-select',
    component: () => import('@/views/RoleSelectView.vue'),
    meta: { auth: true },
  },
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/LoginView.vue'),
    meta: { guest: true },
  },
  {
    path: '/patient',
    component: () => import('@/layouts/PatientLayout.vue'),
    meta: { auth: true, role: 'patient' },
    children: [
      { path: '', name: 'patient-home', redirect: '/patient/detection' },
      {
        path: 'detection',
        name: 'patient-detection',
        component: () => import('@/views/patient/PatientDetection.vue'),
      },
      {
        path: 'medical',
        name: 'patient-medical',
        component: () => import('@/views/patient/PatientMedical.vue'),
      },
      {
        path: 'trend',
        name: 'patient-trend',
        component: () => import('@/views/patient/DetectionTrend.vue'),
      },
      {
        path: 'chat',
        name: 'patient-chat',
        component: () => import('@/views/patient/PatientChat.vue'),
      },
      {
        path: 'knowledge',
        name: 'patient-knowledge',
        component: () => import('@/views/patient/PatientKnowledge.vue'),
      },
      {
        path: 'feedback',
        name: 'patient-feedback',
        component: () => import('@/views/patient/PatientFeedback.vue'),
      },
    ],
  },
  {
    path: '/doctor',
    component: () => import('@/layouts/DoctorLayout.vue'),
    meta: { auth: true, role: 'doctor' },
    children: [
      { path: '', name: 'doctor-home', redirect: '/doctor/chat' },
      {
        path: 'chat',
        name: 'doctor-chat',
        component: () => import('@/views/doctor/DoctorChat.vue'),
      },
      {
        path: 'feedback',
        name: 'doctor-feedback',
        component: () => import('@/views/doctor/DoctorFeedback.vue'),
      },
      {
        path: 'records',
        name: 'doctor-records',
        component: () => import('@/views/doctor/DoctorRecords.vue'),
      },
      {
        path: 'admin',
        name: 'doctor-admin',
        component: () => import('@/views/doctor/AdminPanel.vue'),
        meta: { admin: true },
      },
      {
        path: 'model',
        name: 'model-management',
        component: () => import('@/views/doctor/ModelManagement.vue'),
        meta: { admin: true },
      },
    ],
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

router.beforeEach((to, _from, next) => {
  const token = getToken()
  const user = getUser()

  if (to.meta.guest && token) {
    return next('/role-select')
  }
  if (to.meta.auth && !token) {
    return next({ path: '/login', query: { redirect: to.fullPath } })
  }
  if (to.meta.role === 'patient' && user && !isPatientRole(user.userRole)) {
    return next('/redirect-home')
  }
  if (to.meta.role === 'doctor' && user && !isDoctorRole(user.userRole)) {
    return next('/redirect-home')
  }
  if (to.meta.admin && user && user.userRole !== 'ROLE_ADMIN') {
    return next('/doctor')
  }
  next()
})

export default router
