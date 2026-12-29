#include <windows.h>
static LRESULT CALLBACK P(HWND h,UINT m,WPARAM w,LPARAM l){
  if(m==WM_PAINT){PAINTSTRUCT p;HDC d=BeginPaint(h,&p);RECT r;GetClientRect(h,&r);FillRect(d,&r,CreateSolidBrush(RGB(45,212,191)));DrawTextA(d,"OeziPlay test game",-1,&r,DT_CENTER|DT_VCENTER|DT_SINGLELINE);EndPaint(h,&p);return 0;}
  if(m==WM_DESTROY){PostQuitMessage(0);return 0;}
  return DefWindowProcA(h,m,w,l);}
int WINAPI WinMain(HINSTANCE i,HINSTANCE a,LPSTR c,int s){
  WNDCLASSA k={0};k.lpfnWndProc=P;k.hInstance=i;k.lpszClassName="oezi";RegisterClassA(&k);
  CreateWindowA("oezi","OeziPlay test",WS_OVERLAPPEDWINDOW|WS_VISIBLE,0,0,1280,720,0,0,i,0);
  MSG m;while(GetMessageA(&m,0,0,0)){TranslateMessage(&m);DispatchMessageA(&m);}return 0;}
