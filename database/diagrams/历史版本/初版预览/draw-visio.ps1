$ErrorActionPreference = 'Stop'
$baseDir = $PSScriptRoot
$pages = Get-Content -LiteralPath (Join-Path $baseDir 'er-layout.json') -Raw -Encoding UTF8 | ConvertFrom-Json
$visio = New-Object -ComObject Visio.Application
$visio.Visible = $true
$doc = $visio.Documents.Add('')
$output = Join-Path $baseDir '森知平台-全局与局部ER图.vsdx'
if (Test-Path -LiteralPath $output) { throw 'Visio输出已存在，未覆盖' }
function Style($shape, $text, $kind) {
 $shape.Text = $text
 $shape.CellsU('Char.Font').FormulaU = 'FONT("Microsoft YaHei")'
 $shape.CellsU('Char.Size').FormulaU = '16 pt'
 $shape.CellsU('Para.HorzAlign').FormulaU = '1'
 $shape.CellsU('VerticalAlign').FormulaU = '1'
 $shape.CellsU('LineWeight').FormulaU = '1.2 pt'
 $shape.CellsU('LineColor').FormulaU = 'RGB(0,0,0)'
 $shape.CellsU('FillForegnd').FormulaU = switch ($kind) { 'entity' {'RGB(255,255,255)'} 'relation' {'RGB(255,255,255)'} default {'RGB(255,255,255)'} }
}
function TextBox($page, $x, $y, $w, $h, $text, $size) {
 $s=$page.DrawRectangle($x-$w/2,$y-$h/2,$x+$w/2,$y+$h/2)
 Style $s $text 'text'
 $s.CellsU('LinePattern').FormulaU='0'
 $s.CellsU('FillPattern').FormulaU='0'
 $s.CellsU('Char.Size').FormulaU="$size pt"
 return $s
}
function Edge($page,$x1,$y1,$x2,$y2,$label) {
 $s=$page.DrawLine($x1,$y1,$x2,$y2)
 $s.CellsU('LineColor').FormulaU='RGB(0,0,0)'
 $s.CellsU('LineWeight').FormulaU='0.8 pt'
 if ($label) {
  $lx=$x1+($x2-$x1)*0.37;$ly=$y1+($y2-$y1)*0.37
  $t=TextBox $page $lx $ly 0.5 0.4 $label 16
  $t.CellsU('FillPattern').FormulaU='1'
 }
 return $s
}
$index=0
foreach ($model in $pages) {
 $page=if ($index -eq 0) {$doc.Pages.Item(1)} else {$doc.Pages.Add()}
 $page.Name=$model.name
 $page.PageSheet.CellsU('PageWidth').ResultIU=$model.width
 $page.PageSheet.CellsU('PageHeight').ResultIU=$model.height
 $null=TextBox $page ($model.width/2) ($model.height-0.7) ($model.width-2) 0.7 ("森知平台 E-R图 · " + $model.name) 30
 $null=TextBox $page ($model.width/2) ($model.height-1.5) ($model.width-2) 0.5 '矩形：实体　椭圆：属性（标识属性加下划线）　菱形：联系　1 / m / n：最大基数；可选性与互斥条件见设计说明' 15
 $lookup=@{}
 foreach ($e in $model.entities) {$lookup[$e.name]=$e}
 # Relationships and entity attributes are native editable Visio geometry.
 foreach ($rel in $model.relations) {
  foreach ($side in @('a','b')) {
   $e=$lookup[$rel.$side]
   $null=Edge $page $e.x $e.y $rel.x $rel.y $(if($side -eq 'a'){$rel.ca}else{$rel.cb})
  }
 }
 foreach ($e in $model.entities) {
  $count=$e.attrs.Count
  for ($i=0;$i -lt $count;$i++) {
   $angle=2*[Math]::PI*$i/[Math]::Max($count,1)+[Math]::PI/2
   $ax=$e.x+2.4*[Math]::Cos($angle);$ay=$e.y+1.85*[Math]::Sin($angle)
   $null=Edge $page $e.x $e.y $ax $ay ''
   $a=$page.DrawOval($ax-1.08,$ay-0.37,$ax+1.08,$ay+0.37)
   Style $a $e.attrs[$i] 'attribute'
   $a.CellsU('Char.Size').FormulaU='14 pt'
   if($i -eq 0){$a.CellsU('Char.Style').FormulaU='4'}
  }
  $s=$page.DrawRectangle($e.x-1.15,$e.y-0.42,$e.x+1.15,$e.y+0.42)
  Style $s $e.name 'entity'
 }
 foreach ($rel in $model.relations) {
  $x=[double]$rel.x;$y=[double]$rel.y
  $points=[double[]]@(($x-1.1),$y,$x,($y+0.62),($x+1.1),$y,$x,($y-0.62),($x-1.1),$y)
  $s=$page.DrawPolyline($points,0)
  Style $s $rel.name 'relation'
  $s.CellsU('Char.Size').FormulaU='14 pt'
 }
 $page.Export((Join-Path $baseDir ($model.name+'.svg')))
 Write-Output ('DRAWN '+$model.name+' SHAPES='+$page.Shapes.Count)
 $index++
}
$doc.SaveAs($output)
$visio.ActiveWindow.Page=$doc.Pages.Item(1)
$visio.ActiveWindow.ViewFit=1
Write-Output ('SAVED '+$output)


