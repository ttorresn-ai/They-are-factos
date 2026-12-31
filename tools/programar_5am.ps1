schtasks /create /tn "RtsColonyAutonomia" /tr "cmd /c cd /d C:\Users\ESTUDIANTE\rtscolony && set RTS_AGENTE_MODELO=deepseek/deepseek-flash && py -3 tools\autonomia.py bucle --hasta-presupuesto" /sc ONCE /st 05:00 /f
schtasks /query /tn "RtsColonyAutonomia" /fo LIST
