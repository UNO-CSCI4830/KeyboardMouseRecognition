Get-Process java, javaw, "Automation Assistant" -ErrorAction SilentlyContinue | Stop-Process -Force
Remove-Item "$env:LOCALAPPDATA\AutomationAssistant" -Recurse -Force -ErrorAction SilentlyContinue
