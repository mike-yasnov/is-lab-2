import React, { useState, useEffect } from 'react';
import {
  Container,
  Box,
  Typography,
  Paper,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Button,
  Alert,
  Snackbar,
  CircularProgress,
  Card,
  CardContent,
  Chip,
} from '@mui/material';
import {
  Check as ApproveIcon,
  Close as RejectIcon,
  AdminPanelSettings as AdminIcon,
} from '@mui/icons-material';
import { adminAPI } from '../services/api';

const AdminPage = () => {
  const [pendingAdmins, setPendingAdmins] = useState([]);
  const [loading, setLoading] = useState(true);
  const [snackbar, setSnackbar] = useState({ open: false, message: '', severity: 'success' });

  const fetchPendingAdmins = async () => {
    try {
      setLoading(true);
      const response = await adminAPI.getPendingAdmins();
      setPendingAdmins(response.data);
    } catch (error) {
      console.error('Error fetching pending admins:', error);
      showSnackbar('Ошибка загрузки заявок', 'error');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchPendingAdmins();
  }, []);

  const showSnackbar = (message, severity = 'success') => {
    setSnackbar({ open: true, message, severity });
  };

  const handleApprove = async (userId) => {
    try {
      await adminAPI.approveAdmin(userId);
      showSnackbar('Администратор подтверждён', 'success');
      fetchPendingAdmins();
    } catch (error) {
      showSnackbar('Ошибка подтверждения', 'error');
    }
  };

  const handleReject = async (userId) => {
    try {
      await adminAPI.rejectAdmin(userId);
      showSnackbar('Заявка отклонена', 'info');
      fetchPendingAdmins();
    } catch (error) {
      showSnackbar('Ошибка отклонения', 'error');
    }
  };

  return (
    <Container maxWidth="lg" sx={{ mt: 4, mb: 4 }}>
      <Box sx={{ mb: 4 }}>
        <Typography variant="h4" component="h1" gutterBottom sx={{ fontWeight: 'bold' }}>
          <AdminIcon sx={{ mr: 1, verticalAlign: 'middle' }} />
          Панель администратора
        </Typography>
        <Typography variant="subtitle1" color="text.secondary">
          Управление заявками на регистрацию администраторов
        </Typography>
      </Box>

      <Card elevation={3}>
        <CardContent>
          <Box sx={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', mb: 2 }}>
            <Typography variant="h6">
              Ожидающие подтверждения
            </Typography>
            <Chip 
              label={`${pendingAdmins.length} заявок`} 
              color={pendingAdmins.length > 0 ? 'warning' : 'default'}
            />
          </Box>

          {loading ? (
            <Box sx={{ display: 'flex', justifyContent: 'center', p: 3 }}>
              <CircularProgress />
            </Box>
          ) : pendingAdmins.length === 0 ? (
            <Alert severity="info">
              Нет ожидающих заявок на регистрацию администраторов
            </Alert>
          ) : (
            <TableContainer component={Paper} variant="outlined">
              <Table>
                <TableHead>
                  <TableRow>
                    <TableCell>ID</TableCell>
                    <TableCell>Имя пользователя</TableCell>
                    <TableCell>Роль</TableCell>
                    <TableCell align="right">Действия</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {pendingAdmins.map((admin) => (
                    <TableRow key={admin.id} hover>
                      <TableCell>{admin.id}</TableCell>
                      <TableCell>{admin.username}</TableCell>
                      <TableCell>
                        <Chip label="ADMIN" color="primary" size="small" />
                      </TableCell>
                      <TableCell align="right">
                        <Button
                          variant="contained"
                          color="success"
                          size="small"
                          startIcon={<ApproveIcon />}
                          onClick={() => handleApprove(admin.id)}
                          sx={{ mr: 1 }}
                        >
                          Подтвердить
                        </Button>
                        <Button
                          variant="outlined"
                          color="error"
                          size="small"
                          startIcon={<RejectIcon />}
                          onClick={() => handleReject(admin.id)}
                        >
                          Отклонить
                        </Button>
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </TableContainer>
          )}
        </CardContent>
      </Card>

      <Snackbar
        open={snackbar.open}
        autoHideDuration={6000}
        onClose={() => setSnackbar({ ...snackbar, open: false })}
        anchorOrigin={{ vertical: 'bottom', horizontal: 'right' }}
      >
        <Alert 
          onClose={() => setSnackbar({ ...snackbar, open: false })} 
          severity={snackbar.severity}
          variant="filled"
        >
          {snackbar.message}
        </Alert>
      </Snackbar>
    </Container>
  );
};

export default AdminPage;

