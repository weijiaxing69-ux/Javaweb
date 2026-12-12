$ErrorActionPreference = 'Stop'
$baseDir = [System.IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..\..\最终设计方案\ER图'))
$models = Get-Content -LiteralPath (Join-Path $baseDir 'layout.json') -Raw -Encoding UTF8 | ConvertFrom-Json
$output = Join-Path $baseDir '森知平台最终E-R图-最终2.vsdx'
if (Test-Path -LiteralPath $output) { throw '最终文件已存在；为避免覆盖已编辑图形，请先另存旧文件。' }
$visio = New-Object -ComObject Visio.Application
$visio.Visible = $true
$visio.ScreenUpdating = $false
$doc = $visio.Documents.Add('')

function FormatShape($shape,$label,$fontSize=12) {
 $shape.Text=$label
 $shape.CellsU('Char.Font').FormulaU='FONT("Microsoft YaHei")'
 $shape.CellsU('Char.Size').FormulaU="$fontSize pt"
 $shape.CellsU('Char.Color').FormulaU='RGB(0,0,0)'
 $shape.CellsU('Para.HorzAlign').FormulaU='1'
 $shape.CellsU('VerticalAlign').FormulaU='1'
 $shape.CellsU('LineColor').FormulaU='RGB(0,0,0)'
 $shape.CellsU('LineWeight').FormulaU='0.8 pt'
 $shape.CellsU('FillForegnd').FormulaU='RGB(255,255,255)'
 $shape.CellsU('FillBkgnd').FormulaU='RGB(255,255,255)'
 $shape.CellsU('FillPattern').FormulaU='1'
}
function Text($page,$x,$y,$width,$height,$label,$fontSize=12,$background=$false) {
 $s=$page.DrawRectangle(($x-$width/2),($y-$height/2),($x+$width/2),($y+$height/2))
 FormatShape $s $label $fontSize
 $s.CellsU('LinePattern').FormulaU='0'
 if(!$background){$s.CellsU('FillPattern').FormulaU='0'}
 return $s
}
function Polyline($page,$pairs) {
 $values=[System.Collections.Generic.List[double]]::new()
 foreach($pair in $pairs){$values.Add([double]$pair[0]);$values.Add([double]$pair[1])}
 $s=$page.DrawPolyline($values.ToArray(),0)
 $s.CellsU('FillPattern').FormulaU='0'
 $s.CellsU('LineColor').FormulaU='RGB(0,0,0)'
 $s.CellsU('LineWeight').FormulaU='0.65 pt'
 $s.CellsU('BeginArrow').FormulaU='0'
 $s.CellsU('EndArrow').FormulaU='0'
 return $s
}
$index=0
try {
 foreach($m in $models){
  $page=if($index -eq 0){$doc.Pages.Item(1)}else{$doc.Pages.Add()}
  $page.Name=$m.name
  $page.PageSheet.CellsU('PageWidth').ResultIU=[double]$m.width
  $page.PageSheet.CellsU('PageHeight').ResultIU=[double]$m.height
  $null=Text $page ($m.width/2) ($m.height-0.4) ($m.width-0.5) 0.45 ('森知平台 E-R图  '+$m.name) 20
  $null=Text $page ($m.width/2) ($m.height-0.92) ($m.width-0.5) 0.5 '矩形：实体　椭圆：主要属性　下划线：标识属性　菱形：联系　端标：1 / 0..1 / 0..n（数量范围）' 11
  foreach($edge in $m.edges){$null=Polyline $page $edge.points}
  # Attributes are above/below entities. Relationship connections enter from left/right.
  foreach($e in $m.entities){
   $attributes=@($e.attrs)
   $topCount=[int][Math]::Ceiling($attributes.Count/2.0)
   for($j=0;$j -lt $attributes.Count;$j++){
    $onTop=$j -lt $topCount
    $rowCount=if($onTop){$topCount}else{$attributes.Count-$topCount}
    $column=if($onTop){$j}else{$j-$topCount}
    $offset=($column-($rowCount-1)/2.0)*1.26
    $ax=[double]$e.x+$offset
    $ay=[double]$e.y+$(if($onTop){0.73}else{-0.73})
    $startY=[double]$e.y+$(if($onTop){0.25}else{-0.25})
    $endY=$ay+$(if($onTop){-0.17}else{0.17})
    $null=Polyline $page @(@([double]$e.x,$startY),@($ax,$endY))
    $a=$page.DrawOval(($ax-0.61),($ay-0.17),($ax+0.61),($ay+0.17))
    FormatShape $a $attributes[$j] 8
    if($j -eq 0){$a.CellsU('Char.Style').FormulaU='4'}
   }
   $s=$page.DrawRectangle(($e.x-0.75),($e.y-0.25),($e.x+0.75),($e.y+0.25))
   FormatShape $s $e.label 11
  }
  foreach($r in $m.relations){
   $x=[double]$r.x;$y=[double]$r.y
   $points=[double[]]@(($x-0.675),$y,$x,($y+0.39),($x+0.675),$y,$x,($y-0.39),($x-0.675),$y)
   $s=$page.DrawPolyline($points,0)
   FormatShape $s $r.name 11
  }
  foreach($edge in $m.edges){$null=Text $page $edge.lx $edge.ly 0.46 0.24 $edge.label 9 $true}
  $noteText=(@($m.notes) -join "`n")
  $s=Text $page ($m.width/2) 0.6 ($m.width-0.8) 1.05 $noteText 10
  $s.CellsU('Para.HorzAlign').FormulaU='0'
  $page.Export((Join-Path $baseDir ($m.name+'.svg')))
  Write-Output ('DRAWN '+$m.name+' shapes='+$page.Shapes.Count)
  if($index -eq 0){$doc.SaveAs($output)}else{$doc.Save()}
  $index++
 }
 $visio.ScreenUpdating=$true
 $visio.ActiveWindow.Page=$doc.Pages.Item(1)
 $visio.ActiveWindow.ViewFit=1
 $doc.Save()
 Write-Output ('SAVED '+$output+' PAGES='+$doc.Pages.Count)
} finally {
 $visio.ScreenUpdating=$true
}






